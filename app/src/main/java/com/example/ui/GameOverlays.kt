package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.VoiceMode
import com.example.model.ChatMessage
import com.example.model.PlayerState
import com.example.model.VehicleType
import com.example.ui.theme.DeepCarbon
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.ElevatedSlate
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.MazeEmerald
import com.example.ui.theme.MidnightAsphalt
import com.example.ui.theme.SunsetGold
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViceCoral
import com.example.viewmodel.VoiceHudState

@Composable
fun GarageDialog(
    currentVehicle: VehicleType,
    onSelectVehicle: (VehicleType) -> Unit,
    onDismiss: () -> Unit,
) {
    val vehicles = listOf(
        VehicleType.BANSHEE,
        VehicleType.INFERNUS,
        VehicleType.BUFFALO,
        VehicleType.SANDKING,
        VehicleType.LSPD,
        VehicleType.FOOT,
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepCarbon,
        title = { Text("Los Santosh Vehicle Drop", color = SunsetGold) },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(vehicles) { vt ->
                    val selected = vt == currentVehicle
                    Surface(
                        color = if (selected) SunsetGold.copy(alpha = 0.18f) else ElevatedSlate,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, if (selected) SunsetGold else GlassBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectVehicle(vt) }
                            .testTag("garage_vehicle_${vt.name.lowercase()}"),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.DirectionsCar,
                                    contentDescription = null,
                                    tint = if (selected) SunsetGold else ElectricCyan,
                                )
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(vt.displayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    Text(vt.category, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                }
                            }
                            if (vt != VehicleType.FOOT) {
                                Text(
                                    text = "${(vt.maxSpeed * 3.6f).toInt()} km/h",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MazeEmerald,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = SunsetGold) }
        },
    )
}

@Composable
fun VoiceSquadDialog(
    voiceState: VoiceHudState,
    remotePlayers: List<PlayerState>,
    localUid: String,
    isPeerMuted: (String) -> Boolean,
    onSelectVoiceMode: (VoiceMode) -> Unit,
    onToggleSpeakerMute: () -> Unit,
    onTogglePeerMute: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val peers = remotePlayers.filter { it.userId != localUid }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepCarbon,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Squad Voice Chat", color = ElectricCyan)
                IconButton(onClick = onToggleSpeakerMute) {
                    Icon(
                        imageVector = if (voiceState.speakerMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Toggle speaker audio",
                        tint = if (voiceState.speakerMuted) ViceCoral else MazeEmerald,
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Mic Mode", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VoiceMode.entries) { mode ->
                        val label = when (mode) {
                            VoiceMode.MUTED -> "Muted"
                            VoiceMode.PUSH_TO_TALK -> "Push-to-Talk"
                            VoiceMode.OPEN_MIC -> "Open Mic"
                        }
                        FilterChip(
                            selected = voiceState.mode == mode,
                            onClick = { onSelectVoiceMode(mode) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricCyan.copy(alpha = 0.25f),
                                selectedLabelColor = ElectricCyan,
                            ),
                        )
                    }
                }

                // Live Mic Level VU meter
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (voiceState.isTransmitting) "TRANSMITTING LIVE" else "Mic Monitor",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (voiceState.isTransmitting) MazeEmerald else TextSecondary,
                        )
                        if (!voiceState.hasMicPermission && voiceState.mode != VoiceMode.MUTED) {
                            Text("Mic permission needed", style = MaterialTheme.typography.labelSmall, color = ViceCoral)
                        }
                    }
                    LinearProgressIndicator(
                        progress = { voiceState.micLevel },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp)),
                        color = if (voiceState.isTransmitting) MazeEmerald else SunsetGold,
                        trackColor = ElevatedSlate,
                    )
                }

                Text(
                    text = "Players in Session (${peers.size + 1})",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                )

                if (peers.isEmpty()) {
                    Text(
                        text = "No other drivers in this session yet. Share the room name so friends can join!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 200.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(peers, key = { it.userId }) { peer ->
                            val muted = isPeerMuted(peer.userId)
                            Surface(
                                color = ElevatedSlate,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(if (peer.talking && !muted) MazeEmerald else TextSecondary)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(peer.displayName, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
                                            Text(
                                                text = VehicleType.fromRaw(peer.vehicleType).displayName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary,
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onTogglePeerMute(peer.userId) }) {
                                        Icon(
                                            imageVector = if (muted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                            contentDescription = if (muted) "Unmute player" else "Mute player",
                                            tint = if (muted) ViceCoral else MazeEmerald,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done", color = SunsetGold) }
        },
    )
}

@Composable
fun RadioChatDialog(
    messages: List<ChatMessage>,
    onSendMessage: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    val quickComms = listOf("Meet at Maze Bank!", "Stunt Run at LSIA!", "Watch out, LSPD!", "Nice drift!")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepCarbon,
        title = { Text("Los Santosh Radio Comms", color = SunsetGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickComms) { phrase ->
                        FilterChip(
                            selected = false,
                            onClick = { onSendMessage(phrase) },
                            label = { Text(phrase, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 210.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MidnightAsphalt)
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (messages.isEmpty()) {
                        item {
                            Text(
                                text = "Radio channel quiet. Send a callout to nearby players!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                            )
                        }
                    } else {
                        items(messages, key = { it.id.ifEmpty { "${it.senderName}_${it.text}" } }) { msg ->
                            Column {
                                Text(
                                    text = msg.senderName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary,
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= 200) draft = it },
                        placeholder = { Text("Type radio message...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(6.dp))
                    IconButton(
                        onClick = {
                            if (draft.trim().isNotEmpty()) {
                                onSendMessage(draft)
                                draft = ""
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = SunsetGold)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = SunsetGold) }
        },
    )
}

@Composable
fun PauseMenuDialog(
    sessionName: String,
    playerCount: Int,
    onResetCamera: () -> Unit,
    onLeaveSession: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepCarbon,
        title = { Text(sessionName, color = SunsetGold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "$playerCount driver(s) connected in Los Santosh • Creator: majnu",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                OutlinedButton(
                    onClick = {
                        onResetCamera()
                        onDismiss()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Reset Chase Camera", color = ElectricCyan)
                }
                Button(
                    onClick = {
                        onDismiss()
                        onLeaveSession()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ViceCoral, contentColor = TextPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("leave_session_button"),
                ) {
                    Text("Leave to Session Hub")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Resume", color = SunsetGold) }
        },
    )
}
