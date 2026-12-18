package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.util.Base64
import android.util.Log
import com.example.model.VoiceStream
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.sqrt

enum class VoiceMode {
    MUTED,
    PUSH_TO_TALK,
    OPEN_MIC,
}

class VoiceChatEngine(
    private val scope: CoroutineScope,
    private val onEncodedFrame: suspend (sequence: Long, base64MuLaw: String, active: Boolean) -> Unit,
    private val onMicLevelChanged: (levelNorm: Float, isTransmitting: Boolean) -> Unit,
) {
    companion object {
        private const val TAG = "VoiceChatEngine"
        private const val SAMPLE_RATE = 8000
        private const val FRAME_SAMPLES = 2400 // 300ms per packet (~3.2 KB Base64)
        private const val VAD_RMS_THRESHOLD = 420.0
    }

    @Volatile
    var mode: VoiceMode = VoiceMode.MUTED

    @Volatile
    var pttPressed: Boolean = false

    @Volatile
    var speakerMuted: Boolean = false

    private var captureJob: Job? = null
    private var audioRecord: AudioRecord? = null
    private var sequenceCounter = 1L
    private var wasTransmitting = false

    private val playbackTracks = ConcurrentHashMap<String, AudioTrack>()
    private val lastPlayedSequences = ConcurrentHashMap<String, Long>()
    private val mutedPeers = ConcurrentHashMap.newKeySet<String>()

    fun togglePeerMute(uid: String) {
        if (!mutedPeers.add(uid)) {
            mutedPeers.remove(uid)
        }
    }

    fun isPeerMuted(uid: String): Boolean = mutedPeers.contains(uid)

    @SuppressLint("MissingPermission")
    fun startCaptureIfPermitted() {
        if (captureJob?.isActive == true) return
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(FRAME_SAMPLES * 2)

        val recorder = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf * 2,
            )
        } catch (e: Exception) {
            Log.w(TAG, "AudioRecord creation failed: ${e.message}")
            null
        } ?: return

        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            return
        }

        audioRecord = recorder
        recorder.startRecording()

        captureJob = scope.launch(Dispatchers.IO) {
            val pcmBuffer = ShortArray(FRAME_SAMPLES)
            val muLawBuffer = ByteArray(FRAME_SAMPLES)
            try {
                while (isActive) {
                    val readCount = recorder.read(pcmBuffer, 0, FRAME_SAMPLES)
                    if (readCount <= 0) continue

                    var sumSq = 0.0
                    for (i in 0 until readCount) {
                        val s = pcmBuffer[i].toDouble()
                        sumSq += s * s
                    }
                    val rms = sqrt(sumSq / readCount)
                    val levelNorm = (rms / 6000.0).toFloat().coerceIn(0f, 1f)

                    val shouldTransmit = when (mode) {
                        VoiceMode.MUTED -> false
                        VoiceMode.PUSH_TO_TALK -> pttPressed
                        VoiceMode.OPEN_MIC -> rms >= VAD_RMS_THRESHOLD
                    }

                    onMicLevelChanged(levelNorm, shouldTransmit)

                    if (shouldTransmit) {
                        for (i in 0 until readCount) {
                            muLawBuffer[i] = linearToMuLaw(pcmBuffer[i])
                        }
                        val b64 = Base64.encodeToString(muLawBuffer, 0, readCount, Base64.NO_WRAP)
                        val seq = sequenceCounter++
                        wasTransmitting = true
                        onEncodedFrame(seq, b64, true)
                    } else if (wasTransmitting) {
                        wasTransmitting = false
                        val seq = sequenceCounter++
                        onEncodedFrame(seq, "", false)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Voice capture stopped: ${e.message}")
            } finally {
                try {
                    recorder.stop()
                } catch (_: Exception) {
                }
                recorder.release()
            }
        }
    }

    fun stopCapture() {
        captureJob?.cancel()
        captureJob = null
        audioRecord = null
        wasTransmitting = false
        onMicLevelChanged(0f, false)
    }

    fun playIncomingStreams(streams: List<VoiceStream>, localUid: String) {
        if (speakerMuted) return
        for (stream in streams) {
            if (stream.userId == localUid) continue
            if (!stream.active || stream.audioBase64.isEmpty()) continue
            if (mutedPeers.contains(stream.userId)) continue

            val prevSeq = lastPlayedSequences[stream.userId] ?: -1L
            if (stream.sequence <= prevSeq) continue
            lastPlayedSequences[stream.userId] = stream.sequence

            scope.launch(Dispatchers.IO) {
                try {
                    val encoded = Base64.decode(stream.audioBase64, Base64.DEFAULT)
                    if (encoded.isEmpty()) return@launch
                    val pcm = ShortArray(encoded.size)
                    for (i in encoded.indices) {
                        pcm[i] = muLawToLinear(encoded[i])
                    }
                    val track = getOrCreateTrack(stream.userId) ?: return@launch
                    track.write(pcm, 0, pcm.size)
                } catch (e: Exception) {
                    Log.w(TAG, "Voice playback error for ${stream.userId}: ${e.message}")
                }
            }
        }
    }

    private fun getOrCreateTrack(uid: String): AudioTrack? {
        playbackTracks[uid]?.let { if (it.state == AudioTrack.STATE_INITIALIZED) return it }
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(FRAME_SAMPLES * 2)

        val track = try {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(minBuf * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()
        } catch (e: Exception) {
            Log.w(TAG, "AudioTrack init failed: ${e.message}")
            null
        } ?: return null

        if (track.state != AudioTrack.STATE_INITIALIZED) {
            track.release()
            return null
        }
        track.play()
        playbackTracks[uid] = track
        return track
    }

    fun releaseAll() {
        stopCapture()
        for (track in playbackTracks.values) {
            try {
                track.stop()
                track.release()
            } catch (_: Exception) {
            }
        }
        playbackTracks.clear()
        lastPlayedSequences.clear()
    }

    // Standard ITU-T G.711 mu-law compression (16-bit linear PCM -> 8-bit)
    private fun linearToMuLaw(sample: Short): Byte {
        val bias = 0x84
        val clip = 32635
        var pcm = sample.toInt()
        val sign = if (pcm < 0) {
            pcm = -pcm
            0x80
        } else {
            0
        }
        if (pcm > clip) pcm = clip
        pcm += bias

        var exponent = 7
        var expMask = 0x4000
        while ((pcm and expMask) == 0 && exponent > 0) {
            exponent--
            expMask = expMask shr 1
        }
        val mantissa = (pcm shr (exponent + 3)) and 0x0F
        val ulawByte = (sign or (exponent shl 4) or mantissa).inv()
        return (ulawByte and 0xFF).toByte()
    }

    private fun muLawToLinear(muLawByte: Byte): Short {
        val inv = (muLawByte.toInt() and 0xFF).inv()
        val sign = inv and 0x80
        val exponent = (inv shr 4) and 0x07
        val mantissa = inv and 0x0F
        var sample = ((mantissa shl 3) + 0x84) shl exponent
        sample -= 0x84
        return (if (sign != 0) -sample else sample).toShort()
    }
}
