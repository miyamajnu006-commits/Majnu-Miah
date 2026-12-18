package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.VoiceMode
import com.example.engine.InputControls
import com.example.engine.LosSantoshViewport
import com.example.model.GameSession
import com.example.model.VehicleType
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.HudBacking
import com.example.ui.theme.MazeEmerald
import com.example.ui.theme.MidnightAsphalt
import com.example.ui.theme.PoliceBlue
import com.example.ui.theme.PoliceRed
import com.example.ui.theme.SunsetGold
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.ViceCoral
import com.example.viewmodel.LosSantoshViewModel
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun GameScreen(
    viewModel: LosSantoshViewModel,
    session: GameSession,
) {
    val hud by viewModel.hudState.collectAsStateWithLifecycle()
    val voice by viewModel.voiceState.collectAsStateWithLifecycle()
    val remotePlayers by viewModel.remotePlayers.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val instaPosts by viewModel.instaPosts.collectAsStateWithLifecycle()
    val timeOfDay by viewModel.timeOfDay.collectAsStateWithLifecycle()
    val cameraMode by viewModel.cameraMode.collectAsStateWithLifecycle()
    val banner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val density = LocalDensity.current

    var showPhone by remember { mutableStateOf(false) }
    var initialPhoneApp by remember { mutableStateOf(PhoneApp.HOME) }
    var showGarageDialog by remember { mutableStateOf(false) }
    var showVoiceDialog by remember { mutableStateOf(false) }
    var showChatDialog by remember { mutableStateOf(false) }
    var showPauseDialog by remember { mutableStateOf(false) }

    // Continuous multi-touch input state
    var throttle by remember { mutableFloatStateOf(0f) }
    var brakeReverse by remember { mutableFloatStateOf(0f) }
    var steer by remember { mutableFloatStateOf(0f) }
    var handbrake by remember { mutableStateOf(false) }
    var nitro by remember { mutableStateOf(false) }
    var walkX by remember { mutableFloatStateOf(0f) }
    var walkY by remember { mutableFloatStateOf(0f) }
    var sprint by remember { mutableStateOf(false) }
    var jumpTrigger by remember { mutableStateOf(false) }

    fun pushControls() {
        viewModel.updateControls(
            InputControls(
                throttle = throttle,
                brakeReverse = brakeReverse,
                steer = steer,
                handbrake = handbrake,
                nitro = nitro,
                walkX = walkX,
                walkY = walkY,
                sprint = sprint,
                jumpTrigger = jumpTrigger,
            )
        )
    }

    // Runtime Microphone Permission Launcher
    var pendingVoiceMode by remember { mutableStateOf<VoiceMode?>(null) }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.onMicPermissionResult(granted)
        if (granted && pendingVoiceMode != null) {
            viewModel.setVoiceMode(pendingVoiceMode!!, true)
        }
        pendingVoiceMode = null
    }

    fun requestVoiceMode(targetMode: VoiceMode) {
        if (targetMode == VoiceMode.MUTED) {
            viewModel.setVoiceMode(VoiceMode.MUTED, voice.hasMicPermission)
            return
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            viewModel.setVoiceMode(targetMode, true)
        } else {
            pendingVoiceMode = targetMode
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    BackHandler {
        when {
            showPhone -> showPhone = false
            showGarageDialog -> showGarageDialog = false
            showVoiceDialog -> showVoiceDialog = false
            showChatDialog -> showChatDialog = false
            else -> showPauseDialog = !showPauseDialog
        }
    }

    val cashFormatted = remember(hud.cash) {
        NumberFormat.getNumberInstance(Locale.US).format(hud.cash)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // 1. Fullscreen Hardware-Accelerated 3D OpenGL ES 3.0 Viewport
        LosSantoshViewport(
            renderer = viewModel.cityRenderer,
            modifier = Modifier.fillMaxSize(),
        )

        // 2. 3D-Projected Multiplayer Nametags
        Box(modifier = Modifier.fillMaxSize()) {
            hud.nameTags.forEach { tag ->
                val xPx = tag.screenX.roundToInt() - with(density) { 44.dp.roundToPx() }
                val yPx = tag.screenY.roundToInt() - with(density) { 26.dp.roundToPx() }
                Surface(
                    color = HudBacking,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, if (tag.talking) MazeEmerald else GlassBorder),
                    modifier = Modifier.offset { IntOffset(xPx, yPx) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (tag.talking) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = null,
                                tint = MazeEmerald,
                                modifier = Modifier.size(12.dp),
                            )
                        }
                        Text(
                            text = "${tag.displayName} • ${tag.distanceMeters}m",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextPrimary,
                        )
                    }
                }
            }
        }

        // 3. GTA HUD Overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            // TOP ROW: Radar Minimap (Left) + Status/Actions (Right)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                // Top-Left: Radar + GTA V 3-Bar Strip + District Badge
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    LosSantoshRadar(
                        playerX = hud.playerX,
                        playerZ = hud.playerZ,
                        playerHeadingDeg = hud.playerHeadingDeg,
                        remotePlayers = remotePlayers,
                        localUid = viewModel.currentUserId,
                        wantedStars = hud.wantedStars,
                    )
                    // GTA V 3-Bar Status Strip (Health, Armor, Nitro/Special)
                    Surface(
                        color = HudBacking,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, GlassBorder),
                        modifier = Modifier.width(126.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            LinearProgressIndicator(
                                progress = { hud.health },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                                color = MazeEmerald,
                                trackColor = Color(0x33FFFFFF),
                            )
                            LinearProgressIndicator(
                                progress = { hud.armor },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                                color = ElectricCyan,
                                trackColor = Color(0x33FFFFFF),
                            )
                            LinearProgressIndicator(
                                progress = { hud.nitroCharge },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(2.dp)),
                                color = SunsetGold,
                                trackColor = Color(0x33FFFFFF),
                            )
                        }
                    }
                    Surface(
                        color = HudBacking,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, GlassBorder),
                    ) {
                        Text(
                            text = hud.districtName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = SunsetGold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                // Top-Center: Active Speakers & Stunt Toasts
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 8.dp),
                ) {
                    if (voice.activeSpeakerNames.isNotEmpty()) {
                        Surface(
                            color = MazeEmerald.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, MazeEmerald),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(Icons.Filled.Mic, contentDescription = null, tint = MazeEmerald, modifier = Modifier.size(14.dp))
                                Text(
                                    text = voice.activeSpeakerNames.joinToString(", "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextPrimary,
                                )
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = hud.stuntBanner != null || hud.isDrifting || hud.isAirborne,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        val bannerText = hud.stuntBanner
                            ?: if (hud.isAirborne) "AIRBORNE!" else "DRIFTING!"
                        Surface(
                            color = SunsetGold,
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text(
                                text = bannerText,
                                style = MaterialTheme.typography.labelLarge,
                                color = MidnightAsphalt,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                }

                // Top-Right: Cash, Wanted Stars, Action Bar
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        color = HudBacking,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, GlassBorder),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = "$$cashFormatted",
                                style = MaterialTheme.typography.titleLarge,
                                color = MazeEmerald,
                            )
                            Text(
                                text = "STUNT ${hud.stuntScore} • ${remotePlayers.size.coerceAtLeast(1)} ONLINE",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                            )
                            if (hud.wantedStars > 0) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.padding(top = 2.dp),
                                ) {
                                    repeat(5) { idx ->
                                        val lit = idx < hud.wantedStars
                                        Icon(
                                            imageVector = Icons.Filled.Star,
                                            contentDescription = null,
                                            tint = if (lit) (if (idx % 2 == 0) PoliceRed else PoliceBlue) else Color(0x33FFFFFF),
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Compact HUD Toolbar (all 48dp accessible IconButtons)
                    Surface(
                        color = HudBacking,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, GlassBorder),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { viewModel.cycleCameraMode() },
                                modifier = Modifier.testTag("camera_mode_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Videocam,
                                    contentDescription = "${stringResource(R.string.camera_mode_desc)}: ${cameraMode.label}",
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(
                                onClick = { viewModel.cycleTimeOfDay() },
                                modifier = Modifier.testTag("time_of_day_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WbTwilight,
                                    contentDescription = "Cycle time of day: ${timeOfDay.label}",
                                    tint = SunsetGold,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(
                                onClick = { showGarageDialog = true },
                                modifier = Modifier.testTag("garage_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DirectionsCar,
                                    contentDescription = "Open Garage",
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(
                                onClick = { showVoiceDialog = true },
                                modifier = Modifier.testTag("voice_settings_button"),
                            ) {
                                Icon(
                                    imageVector = if (voice.mode == VoiceMode.MUTED) Icons.Filled.MicOff else Icons.Filled.Mic,
                                    contentDescription = "Voice Chat Settings",
                                    tint = if (voice.isTransmitting) MazeEmerald else if (voice.mode == VoiceMode.MUTED) TextSecondary else ElectricCyan,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(
                                onClick = { showChatDialog = true },
                                modifier = Modifier.testTag("chat_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Chat,
                                    contentDescription = "Radio Chat",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(
                                onClick = { showPauseDialog = true },
                                modifier = Modifier.testTag("session_menu_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Menu,
                                    contentDescription = "Session Menu",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }

                    // iFruit Smartphone & SnapGram Quick Dock
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(
                            color = Color(0xCC1E1B4B),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color(0xAAE1306C)),
                            onClick = {
                                initialPhoneApp = PhoneApp.SNAPGRAM
                                showPhone = true
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("snapgram_shortcut_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PhotoCamera,
                                    contentDescription = "Open SnapGram Insta",
                                    tint = Color(0xFFF472B6),
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "INSTA (${instaPosts.size})",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                            }
                        }

                        Surface(
                            color = HudBacking,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.7f)),
                            onClick = {
                                initialPhoneApp = PhoneApp.HOME
                                showPhone = true
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("phone_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PhoneAndroid,
                                    contentDescription = stringResource(R.string.ifruit_phone_desc),
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "PHONE",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ElectricCyan,
                                )
                            }
                        }
                    }
                }
            }

            // BOTTOM CONTROLS LAYER
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                // Bottom-Left: Steering Pad (in car) or Analog Thumbstick (on foot) + PTT Voice Button
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.Start,
                ) {
                    // Quick Push-To-Talk / Mic Toggle Pill
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val pttActive = voice.isTransmitting
                        Surface(
                            color = if (pttActive) MazeEmerald else HudBacking,
                            shape = CircleShape,
                            border = BorderStroke(
                                1.5.dp,
                                if (pttActive) Color.White else if (voice.mode != VoiceMode.MUTED) ElectricCyan else GlassBorder,
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .pointerInput(voice.mode, voice.hasMicPermission) {
                                    awaitPointerEventScope {
                                        while (true) {
                                            val ev = awaitPointerEvent()
                                            val isDown = ev.changes.any { it.pressed }
                                            if (isDown) {
                                                ev.changes.forEach { it.consume() }
                                                if (voice.mode == VoiceMode.MUTED || !voice.hasMicPermission) {
                                                    requestVoiceMode(VoiceMode.PUSH_TO_TALK)
                                                }
                                                viewModel.setPushToTalkPressed(true)
                                            } else {
                                                viewModel.setPushToTalkPressed(false)
                                            }
                                        }
                                    }
                                }
                                .testTag("voice_ptt_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = if (voice.mode == VoiceMode.MUTED) Icons.Filled.MicOff else Icons.Filled.Mic,
                                    contentDescription = "Hold to talk",
                                    tint = if (pttActive) MidnightAsphalt else ElectricCyan,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = when {
                                        pttActive -> "TALKING"
                                        voice.mode == VoiceMode.OPEN_MIC -> "OPEN MIC"
                                        voice.mode == VoiceMode.PUSH_TO_TALK -> stringResource(R.string.voice_ptt_hint)
                                        else -> "TAP TO TALK"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (pttActive) MidnightAsphalt else TextPrimary,
                                )
                            }
                        }
                    }

                    if (hud.vehicleType == VehicleType.FOOT) {
                        AnalogThumbstick(
                            onMoveChanged = { wx, wy ->
                                walkX = wx
                                walkY = wy
                                pushControls()
                            },
                        )
                    } else {
                        SteeringTouchPad(
                            onSteerChanged = { s ->
                                steer = s
                                pushControls()
                            },
                        )
                    }
                }

                // Bottom-Center: Speedometer & Nitro Gauge (when in vehicle)
                if (hud.vehicleType != VehicleType.FOOT) {
                    Surface(
                        color = HudBacking,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, GlassBorder),
                        modifier = Modifier.padding(horizontal = 6.dp),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                text = "${hud.speedKmh}",
                                style = MaterialTheme.typography.headlineMedium,
                                color = if (hud.isNitroActive) ElectricCyan else TextPrimary,
                            )
                            Text(
                                text = "KM/H • ${hud.vehicleType.displayName.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                            )
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { hud.nitroCharge },
                                modifier = Modifier
                                    .width(86.dp)
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = ElectricCyan,
                                trackColor = Color(0x33FFFFFF),
                            )
                        }
                    }
                }

                // Bottom-Right: Enter/Exit Car + Pedals / On-Foot Actions
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val canEnter = hud.vehicleType == VehicleType.FOOT && hud.nearbyVehicleName != null
                    val inCar = hud.vehicleType != VehicleType.FOOT
                    if (inCar || canEnter) {
                        Surface(
                            color = SunsetGold,
                            shape = RoundedCornerShape(14.dp),
                            onClick = { viewModel.toggleEnterExitVehicle() },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("enter_exit_vehicle_button"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DirectionsCar,
                                    contentDescription = if (inCar) "Exit vehicle" else "Enter vehicle",
                                    tint = MidnightAsphalt,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = if (inCar) stringResource(R.string.exit_vehicle) else "ENTER ${hud.nearbyVehicleName?.uppercase()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MidnightAsphalt,
                                )
                            }
                        }
                    }

                    if (hud.vehicleType == VehicleType.FOOT) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TouchHoldActionButton(
                                label = stringResource(R.string.sprint_btn),
                                accentColor = ElectricCyan,
                                tag = "sprint_button",
                                onPressedChanged = { down ->
                                    sprint = down
                                    pushControls()
                                },
                                modifier = Modifier.size(width = 84.dp, height = 56.dp),
                            )
                            TouchHoldActionButton(
                                label = stringResource(R.string.jump_btn),
                                accentColor = SunsetGold,
                                tag = "jump_button",
                                onPressedChanged = { down ->
                                    jumpTrigger = down
                                    pushControls()
                                },
                                modifier = Modifier.size(width = 84.dp, height = 56.dp),
                            )
                        }
                    } else {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                TouchHoldActionButton(
                                    label = stringResource(R.string.nitro_pedal),
                                    accentColor = ElectricCyan,
                                    tag = "nitro_button",
                                    onPressedChanged = { down ->
                                        nitro = down
                                        pushControls()
                                    },
                                    modifier = Modifier.size(width = 78.dp, height = 48.dp),
                                )
                                TouchHoldActionButton(
                                    label = stringResource(R.string.drift_pedal),
                                    accentColor = SunsetGold,
                                    tag = "drift_button",
                                    onPressedChanged = { down ->
                                        handbrake = down
                                        pushControls()
                                    },
                                    modifier = Modifier.size(width = 78.dp, height = 48.dp),
                                )
                            }
                            TouchHoldActionButton(
                                label = stringResource(R.string.brake_pedal),
                                accentColor = ViceCoral,
                                tag = "brake_pedal",
                                onPressedChanged = { down ->
                                    brakeReverse = if (down) 1f else 0f
                                    pushControls()
                                },
                                modifier = Modifier.size(width = 66.dp, height = 84.dp),
                            )
                            TouchHoldActionButton(
                                label = stringResource(R.string.gas_pedal),
                                accentColor = MazeEmerald,
                                tag = "gas_pedal",
                                onPressedChanged = { down ->
                                    throttle = if (down) 1f else 0f
                                    pushControls()
                                },
                                modifier = Modifier.size(width = 74.dp, height = 104.dp),
                            )
                        }
                    }
                }
            }
        }

        if (showPhone) {
            PhoneOverlay(
                hud = hud,
                voiceState = voice,
                timeOfDay = timeOfDay,
                cameraMode = cameraMode,
                remotePlayers = remotePlayers,
                localUid = viewModel.currentUserId,
                chatMessages = chatMessages,
                instaPosts = instaPosts,
                isPeerMuted = { viewModel.isPeerMuted(it) },
                onPostInsta = { caption, filter -> viewModel.postToInsta(caption, filter) },
                onToggleInstaLike = { post -> viewModel.toggleInstaLike(post) },
                onSendChat = { msg -> viewModel.sendRadioChat(msg) },
                onSelectVoiceMode = { mode -> requestVoiceMode(mode) },
                onToggleSpeakerMute = { viewModel.toggleSpeakerMute() },
                onTogglePeerMute = { uid -> viewModel.togglePeerMute(uid) },
                onRequestVehicle = { vt -> viewModel.switchGarageVehicle(vt) },
                onBribeLspd = { viewModel.bribeLspd() },
                onBuyArmorAndRepair = { viewModel.buyArmorAndRepair() },
                onCycleTimeOfDay = { viewModel.cycleTimeOfDay() },
                onSelectCameraMode = { mode -> viewModel.selectCameraMode(mode) },
                onResetCamera = { viewModel.resetCameraOrbit() },
                onClose = { showPhone = false },
                initialApp = initialPhoneApp,
            )
        }

        if (banner != null) {
            Snackbar(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(top = 12.dp, start = 16.dp, end = 16.dp),
                action = {
                    TextButton(onClick = { viewModel.clearBanner() }) {
                        Text("OK", color = SunsetGold)
                    }
                },
            ) {
                Text(banner ?: "")
            }
        }
    }

    if (showGarageDialog) {
        GarageDialog(
            currentVehicle = hud.vehicleType,
            onSelectVehicle = { vt ->
                viewModel.switchGarageVehicle(vt)
                showGarageDialog = false
            },
            onDismiss = { showGarageDialog = false },
        )
    }

    if (showVoiceDialog) {
        VoiceSquadDialog(
            voiceState = voice,
            remotePlayers = remotePlayers,
            localUid = viewModel.currentUserId,
            isPeerMuted = { viewModel.isPeerMuted(it) },
            onSelectVoiceMode = { mode -> requestVoiceMode(mode) },
            onToggleSpeakerMute = { viewModel.toggleSpeakerMute() },
            onTogglePeerMute = { viewModel.togglePeerMute(it) },
            onDismiss = { showVoiceDialog = false },
        )
    }

    if (showChatDialog) {
        RadioChatDialog(
            messages = chatMessages,
            onSendMessage = { viewModel.sendRadioChat(it) },
            onDismiss = { showChatDialog = false },
        )
    }

    if (showPauseDialog) {
        PauseMenuDialog(
            sessionName = session.name,
            playerCount = remotePlayers.size.coerceAtLeast(1),
            onResetCamera = { viewModel.resetCameraOrbit() },
            onLeaveSession = { viewModel.leaveSession() },
            onDismiss = { showPauseDialog = false },
        )
    }
}
