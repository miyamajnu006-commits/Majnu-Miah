package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WbTwilight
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.audio.VoiceMode
import com.example.model.CameraMode
import com.example.model.ChatMessage
import com.example.model.InstaFilter
import com.example.model.InstaPost
import com.example.model.PlayerState
import com.example.model.TimeOfDay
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
import com.example.viewmodel.ActiveHudState
import com.example.viewmodel.VoiceHudState
import java.text.NumberFormat
import java.util.Locale

enum class PhoneApp {
    HOME,
    SNAPGRAM,
    MESSAGES,
    VOICE,
    MECHANIC,
    MAZE_BANK,
    SETTINGS,
}

@Composable
fun PhoneOverlay(
    hud: ActiveHudState,
    voiceState: VoiceHudState,
    timeOfDay: TimeOfDay,
    cameraMode: CameraMode,
    remotePlayers: List<PlayerState>,
    localUid: String,
    chatMessages: List<ChatMessage>,
    instaPosts: List<InstaPost>,
    isPeerMuted: (String) -> Boolean,
    onPostInsta: (String, InstaFilter) -> Unit,
    onToggleInstaLike: (InstaPost) -> Unit,
    onSendChat: (String) -> Unit,
    onSelectVoiceMode: (VoiceMode) -> Unit,
    onToggleSpeakerMute: () -> Unit,
    onTogglePeerMute: (String) -> Unit,
    onRequestVehicle: (VehicleType) -> Unit,
    onBribeLspd: () -> Unit,
    onBuyArmorAndRepair: () -> Unit,
    onCycleTimeOfDay: () -> Unit,
    onSelectCameraMode: (CameraMode) -> Unit,
    onResetCamera: () -> Unit,
    onClose: () -> Unit,
    initialApp: PhoneApp = PhoneApp.HOME,
) {
    var activeApp by remember(initialApp) { mutableStateOf(initialApp) }

    BackHandler {
        if (activeApp != PhoneApp.HOME) {
            activeApp = PhoneApp.HOME
        } else {
            onClose()
        }
    }

    val clockText = when (timeOfDay) {
        TimeOfDay.GOLDEN_HOUR -> "18:42"
        TimeOfDay.NOON -> "13:15"
        TimeOfDay.NEON_NIGHT -> "23:50"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x88000000))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(12.dp),
        contentAlignment = Alignment.CenterEnd,
    ) {
        // Smartphone Outer Metallic Chassis
        Surface(
            color = Color(0xFF0C1118),
            shape = RoundedCornerShape(30.dp),
            border = BorderStroke(2.5.dp, Color(0xFF334155)),
            shadowElevation = 18.dp,
            modifier = Modifier
                .widthIn(min = 300.dp, max = 370.dp)
                .fillMaxHeight(0.94f)
                .testTag("ifruit_phone_container"),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Status Bar (iFruit / majnu OS)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF070A0F))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SignalCellularAlt,
                            contentDescription = null,
                            tint = MazeEmerald,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "iFruit 5G • majnu OS",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                        )
                    }
                    Text(
                        text = clockText,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = TextPrimary,
                    )
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("close_phone_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Put away phone",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }

                // App Header Bar when inside sub-app
                if (activeApp != PhoneApp.HOME) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ElevatedSlate)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { activeApp = PhoneApp.HOME },
                            modifier = Modifier.testTag("phone_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Phone Home",
                                tint = SunsetGold,
                            )
                        }
                        Text(
                            text = when (activeApp) {
                                PhoneApp.SNAPGRAM -> "SnapGram (Insta)"
                                PhoneApp.MESSAGES -> "Radio Messages"
                                PhoneApp.VOICE -> "Squad Voice"
                                PhoneApp.MECHANIC -> "Los Santosh Customs"
                                PhoneApp.MAZE_BANK -> "Maze Bank & Lester"
                                PhoneApp.SETTINGS -> "Settings & Creator"
                                PhoneApp.HOME -> ""
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                    }
                }

                // Active Screen Content
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF0E1624), Color(0xFF090D14))
                            )
                        )
                ) {
                    when (activeApp) {
                        PhoneApp.HOME -> PhoneHomeGrid(
                            hud = hud,
                            instaCount = instaPosts.size,
                            chatCount = chatMessages.size,
                            onlineCount = remotePlayers.size.coerceAtLeast(1),
                            onOpenApp = { activeApp = it },
                        )
                        PhoneApp.SNAPGRAM -> SnapGramApp(
                            hud = hud,
                            posts = instaPosts,
                            localUid = localUid,
                            onPost = onPostInsta,
                            onToggleLike = onToggleInstaLike,
                        )
                        PhoneApp.MESSAGES -> PhoneMessagesApp(
                            messages = chatMessages,
                            onSendMessage = onSendChat,
                        )
                        PhoneApp.VOICE -> PhoneVoiceApp(
                            voiceState = voiceState,
                            remotePlayers = remotePlayers,
                            localUid = localUid,
                            isPeerMuted = isPeerMuted,
                            onSelectVoiceMode = onSelectVoiceMode,
                            onToggleSpeakerMute = onToggleSpeakerMute,
                            onTogglePeerMute = onTogglePeerMute,
                        )
                        PhoneApp.MECHANIC -> PhoneMechanicApp(
                            currentVehicle = hud.vehicleType,
                            onSelectVehicle = { vt ->
                                onRequestVehicle(vt)
                                onClose()
                            },
                        )
                        PhoneApp.MAZE_BANK -> PhoneMazeBankApp(
                            hud = hud,
                            onBribeLspd = onBribeLspd,
                            onBuyArmor = onBuyArmorAndRepair,
                        )
                        PhoneApp.SETTINGS -> PhoneSettingsApp(
                            timeOfDay = timeOfDay,
                            cameraMode = cameraMode,
                            onCycleTimeOfDay = onCycleTimeOfDay,
                            onSelectCameraMode = onSelectCameraMode,
                            onResetCamera = onResetCamera,
                        )
                    }
                }

                // Home Indicator Pill
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF070A0F))
                        .clickable { activeApp = PhoneApp.HOME }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .width(96.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(Color(0x66FFFFFF))
                    )
                }
            }
        }
    }
}

@Composable
private fun PhoneHomeGrid(
    hud: ActiveHudState,
    instaCount: Int,
    chatCount: Int,
    onlineCount: Int,
    onOpenApp: (PhoneApp) -> Unit,
) {
    val cashStr = remember(hud.cash) {
        NumberFormat.getNumberInstance(Locale.US).format(hud.cash)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Quick Wallpaper Widget
        Surface(
            color = DeepCarbon.copy(alpha = 0.85f),
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, SunsetGold.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = hud.districtName.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = SunsetGold,
                )
                Text(
                    text = "$$cashStr",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MazeEmerald,
                )
                Text(
                    text = "${hud.vehicleType.displayName} • $onlineCount online • Creator: majnu",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PhoneIconTile(
                title = "SnapGram",
                subtitle = "$instaCount snaps",
                icon = Icons.Filled.PhotoCamera,
                accent = Color(0xFFE1306C),
                tag = "phone_app_snapgram",
                onClick = { onOpenApp(PhoneApp.SNAPGRAM) },
                modifier = Modifier.weight(1f),
            )
            PhoneIconTile(
                title = "Radio",
                subtitle = "$chatCount msgs",
                icon = Icons.AutoMirrored.Filled.Chat,
                accent = ElectricCyan,
                tag = "phone_app_radio",
                onClick = { onOpenApp(PhoneApp.MESSAGES) },
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PhoneIconTile(
                title = "Squad Mic",
                subtitle = "Live Voice",
                icon = Icons.Filled.Mic,
                accent = MazeEmerald,
                tag = "phone_app_voice",
                onClick = { onOpenApp(PhoneApp.VOICE) },
                modifier = Modifier.weight(1f),
            )
            PhoneIconTile(
                title = "Mechanic",
                subtitle = "Drop Ride",
                icon = Icons.Filled.DirectionsCar,
                accent = SunsetGold,
                tag = "phone_app_mechanic",
                onClick = { onOpenApp(PhoneApp.MECHANIC) },
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PhoneIconTile(
                title = "Maze Bank",
                subtitle = "Lester & Gear",
                icon = Icons.Filled.AccountBalance,
                accent = Color(0xFF2CE59B),
                tag = "phone_app_mazebank",
                onClick = { onOpenApp(PhoneApp.MAZE_BANK) },
                modifier = Modifier.weight(1f),
            )
            PhoneIconTile(
                title = "Settings",
                subtitle = "Cam & majnu",
                icon = Icons.Filled.Settings,
                accent = Color(0xFF94A3B8),
                tag = "phone_app_settings",
                onClick = { onOpenApp(PhoneApp.SETTINGS) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun PhoneIconTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = ElevatedSlate.copy(alpha = 0.9f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
        onClick = onClick,
        modifier = modifier
            .height(94.dp)
            .testTag(tag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(title, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            }
        }
    }
}

@Composable
private fun SnapGramApp(
    hud: ActiveHudState,
    posts: List<InstaPost>,
    localUid: String,
    onPost: (String, InstaFilter) -> Unit,
    onToggleLike: (InstaPost) -> Unit,
) {
    var caption by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(InstaFilter.SUNSET) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Post Composer Card
        item {
            Surface(
                color = DeepCarbon,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0x66E1306C)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CameraAlt,
                            contentDescription = null,
                            tint = Color(0xFFE1306C),
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "SNAP FROM ${hud.districtName.uppercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = SunsetGold,
                        )
                    }
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { if (it.length <= 220) caption = it },
                        placeholder = { Text("Caption your Los Santosh ride...") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("snapgram_caption_input"),
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(InstaFilter.entries) { filter ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { selectedFilter = filter },
                                label = { Text(filter.label, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Color(0xFFE1306C).copy(alpha = 0.25f),
                                    selectedLabelColor = Color.White,
                                ),
                            )
                        }
                    }
                    Button(
                        onClick = {
                            if (caption.trim().isNotEmpty()) {
                                onPost(caption, selectedFilter)
                                caption = ""
                            }
                        },
                        enabled = caption.trim().isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFE1306C),
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("snapgram_post_button"),
                    ) {
                        Text("POST TO SNAPGRAM", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (posts.isEmpty()) {
            item {
                Surface(
                    color = ElevatedSlate.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "No SnapGram posts in this lobby yet. Capture your ride & drop the first post!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
        } else {
            items(posts, key = { it.id.ifEmpty { "${it.userId}_${it.caption}" } }) { post ->
                val filter = InstaFilter.fromRaw(post.filterStyle)
                val gradient = when (filter) {
                    InstaFilter.SUNSET -> listOf(Color(0xFF9A3412), Color(0xFFF59E0B), Color(0xFF1E1B4B))
                    InstaFilter.VICE -> listOf(Color(0xFF701A75), Color(0xFFEC4899), Color(0xFF06B6D4))
                    InstaFilter.GOLD -> listOf(Color(0xFF422006), Color(0xFFEAB308), Color(0xFF0F172A))
                    InstaFilter.NOIR -> listOf(Color(0xFF090D16), Color(0xFF334155), Color(0xFF1E293B))
                }
                val isLiked = post.likedBy.contains(localUid)
                val vehicle = VehicleType.fromRaw(post.vehicleType)

                Surface(
                    color = DeepCarbon,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, GlassBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(SunsetGold.copy(alpha = 0.25f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = post.authorName.take(1).uppercase(),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = SunsetGold,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Column {
                                    Text(post.authorName, style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                                    Text("${post.district} • ${vehicle.displayName}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                }
                            }
                            Surface(color = ElevatedSlate, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = filter.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                )
                            }
                        }

                        // Stylized Los Santosh Snap Card
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.linearGradient(gradient))
                                .padding(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationCity,
                                contentDescription = null,
                                tint = Color(0x44FFFFFF),
                                modifier = Modifier
                                    .size(72.dp)
                                    .align(Alignment.BottomEnd),
                            )
                            Column(
                                modifier = Modifier.align(Alignment.BottomStart),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = vehicle.displayName.uppercase(),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                )
                                Text(
                                    text = post.district,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xDDFFFFFF),
                                )
                            }
                        }

                        Text(
                            text = post.caption,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            IconButton(
                                onClick = { onToggleLike(post) },
                                modifier = Modifier.testTag("snapgram_like_${post.id}"),
                            ) {
                                Icon(
                                    imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                    contentDescription = if (isLiked) "Unlike snap" else "Like snap",
                                    tint = if (isLiked) Color(0xFFE1306C) else TextSecondary,
                                )
                            }
                            Text(
                                text = "${post.likedBy.size} likes",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isLiked) Color(0xFFE1306C) else TextSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhoneMessagesApp(
    messages: List<ChatMessage>,
    onSendMessage: (String) -> Unit,
) {
    var draft by remember { mutableStateOf("") }
    val quickComms = listOf("Maze Bank!", "LSIA Stunts", "LSPD Hot!", "SnapGram?")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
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
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(MidnightAsphalt)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (messages.isEmpty()) {
                item {
                    Text(
                        text = "No radio messages yet. Ping squadmates!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            } else {
                items(messages, key = { it.id.ifEmpty { "${it.senderName}_${it.text}" } }) { msg ->
                    Column {
                        Text(msg.senderName, style = MaterialTheme.typography.labelSmall, color = ElectricCyan, fontWeight = FontWeight.Bold)
                        Text(msg.text, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = draft,
                onValueChange = { if (it.length <= 200) draft = it },
                placeholder = { Text("Text squad...") },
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
                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message", tint = SunsetGold)
            }
        }
    }
}

@Composable
private fun PhoneVoiceApp(
    voiceState: VoiceHudState,
    remotePlayers: List<PlayerState>,
    localUid: String,
    isPeerMuted: (String) -> Boolean,
    onSelectVoiceMode: (VoiceMode) -> Unit,
    onToggleSpeakerMute: () -> Unit,
    onTogglePeerMute: (String) -> Unit,
) {
    val peers = remotePlayers.filter { it.userId != localUid }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Voice Channel", style = MaterialTheme.typography.titleMedium, color = ElectricCyan)
            IconButton(onClick = onToggleSpeakerMute) {
                Icon(
                    imageVector = if (voiceState.speakerMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "Speaker mute",
                    tint = if (voiceState.speakerMuted) ViceCoral else MazeEmerald,
                )
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(VoiceMode.entries) { mode ->
                val label = when (mode) {
                    VoiceMode.MUTED -> "Muted"
                    VoiceMode.PUSH_TO_TALK -> "PTT"
                    VoiceMode.OPEN_MIC -> "Open Mic"
                }
                FilterChip(
                    selected = voiceState.mode == mode,
                    onClick = { onSelectVoiceMode(mode) },
                    label = { Text(label) },
                )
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
        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (peers.isEmpty()) {
                item {
                    Text(
                        text = "Waiting for nearby players in Los Santosh...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            } else {
                items(peers, key = { it.userId }) { peer ->
                    val muted = isPeerMuted(peer.userId)
                    Surface(color = ElevatedSlate, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(peer.displayName, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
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
}

@Composable
private fun PhoneMechanicApp(
    currentVehicle: VehicleType,
    onSelectVehicle: (VehicleType) -> Unit,
) {
    val vehicles = listOf(
        VehicleType.BANSHEE,
        VehicleType.INFERNUS,
        VehicleType.BUFFALO,
        VehicleType.SANDKING,
        VehicleType.LSPD,
        VehicleType.FOOT,
    )
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(vehicles) { vt ->
            val selected = vt == currentVehicle
            Surface(
                color = if (selected) SunsetGold.copy(alpha = 0.2f) else ElevatedSlate,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, if (selected) SunsetGold else GlassBorder),
                onClick = { onSelectVehicle(vt) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(vt.displayName, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text(vt.category, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    if (vt != VehicleType.FOOT) {
                        Text("${(vt.maxSpeed * 3.6f).toInt()} km/h", style = MaterialTheme.typography.labelLarge, color = MazeEmerald)
                    }
                }
            }
        }
    }
}

@Composable
private fun PhoneMazeBankApp(
    hud: ActiveHudState,
    onBribeLspd: () -> Unit,
    onBuyArmor: () -> Unit,
) {
    val cashStr = remember(hud.cash) {
        NumberFormat.getNumberInstance(Locale.US).format(hud.cash)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Surface(
            color = DeepCarbon,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MazeEmerald.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("MAZE BANK ACCOUNT", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Text("$$cashStr", style = MaterialTheme.typography.headlineMedium, color = MazeEmerald)
                Text("Stunt Score: ${hud.stuntScore}", style = MaterialTheme.typography.labelMedium, color = SunsetGold)
            }
        }

        Button(
            onClick = onBribeLspd,
            enabled = hud.wantedStars > 0 && hud.cash >= 1000L,
            colors = ButtonDefaults.buttonColors(containerColor = ViceCoral, contentColor = Color.White),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("bribe_lspd_button"),
        ) {
            Icon(Icons.Filled.Security, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Lester Clear Wanted (-$1,000)")
        }

        Button(
            onClick = onBuyArmor,
            enabled = hud.cash >= 400L,
            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = MidnightAsphalt),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("buy_armor_button"),
        ) {
            Icon(Icons.Filled.Shield, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Heavy Armor & Nitro (-$400)", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PhoneSettingsApp(
    timeOfDay: TimeOfDay,
    cameraMode: CameraMode,
    onCycleTimeOfDay: () -> Unit,
    onSelectCameraMode: (CameraMode) -> Unit,
    onResetCamera: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("GTA Camera Angle", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(CameraMode.entries) { mode ->
                FilterChip(
                    selected = cameraMode == mode,
                    onClick = { onSelectCameraMode(mode) },
                    label = { Text(mode.label) },
                    leadingIcon = { Icon(Icons.Filled.Videocam, contentDescription = null, modifier = Modifier.size(16.dp)) },
                )
            }
        }

        OutlinedButton(
            onClick = onCycleTimeOfDay,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            Icon(Icons.Filled.WbTwilight, contentDescription = null, tint = SunsetGold)
            Spacer(Modifier.width(8.dp))
            Text("Atmosphere: ${timeOfDay.label}", color = SunsetGold)
        }

        OutlinedButton(
            onClick = onResetCamera,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            Text("Center Chase Camera", color = ElectricCyan)
        }

        Spacer(Modifier.weight(1f))

        Surface(
            color = DeepCarbon,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, SunsetGold.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("LOS SANTOSH • MAJNU EDITION", style = MaterialTheme.typography.labelMedium, color = SunsetGold)
                Text(
                    text = "Creator: majnu\nOpen-World 3D Physics, Real-Time Multiplayer, Voice Chat & SnapGram.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )
            }
        }
    }
}
