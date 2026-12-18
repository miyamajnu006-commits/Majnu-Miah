package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.signOut
import com.example.model.GameSession
import com.example.model.SessionVisibility
import com.example.model.TimeOfDay
import com.example.model.UiState
import com.example.model.UserProfile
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
import com.example.viewmodel.LosSantoshViewModel
import java.text.NumberFormat
import java.util.Locale

@Composable
fun LobbyScreen(
    viewModel: LosSantoshViewModel,
) {
    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val publicSessionsState by viewModel.publicSessionsState.collectAsStateWithLifecycle()
    val crewSessionsState by viewModel.crewSessionsState.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val banner by viewModel.statusBanner.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var showCreateDialog by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }

    val profile = (profileState as? UiState.Success)?.data
    val cashFormatted = remember(profile?.cash) {
        NumberFormat.getNumberInstance(Locale.US).format(profile?.cash ?: 5000L)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MidnightAsphalt)
    ) {
        // Atmospheric Backdrop
        Image(
            painter = painterResource(id = R.drawable.img_los_santosh_banner_1797567362027),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.25f,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xBB0A0E14), Color(0xEE0A0E14), MidnightAsphalt)
                    )
                )
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val isWide = maxWidth >= 700.dp

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 900.dp)
                    .align(Alignment.TopCenter),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Top Bar
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "LOS SANTOSH",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = SunsetGold,
                                )
                                Surface(
                                    color = ElectricCyan.copy(alpha = 0.15f),
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.5f)),
                                ) {
                                    Text(
                                        text = "BY MAJNU",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElectricCyan,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                            Text(
                                text = if (profile != null) "${profile.displayName} • $$cashFormatted" else "Loading driver...",
                                style = MaterialTheme.typography.labelLarge,
                                color = MazeEmerald,
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = { showProfileDialog = true },
                                modifier = Modifier.testTag("garage_profile_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Tune,
                                    contentDescription = stringResource(R.string.garage_profile),
                                    tint = TextPrimary,
                                )
                            }
                            IconButton(
                                onClick = { signOut(credentialManager, scope) },
                                modifier = Modifier.testTag("sign_out_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                    contentDescription = stringResource(R.string.sign_out),
                                    tint = TextSecondary,
                                )
                            }
                        }
                    }
                }

                // Hero Quick-Play Card
                item {
                    Surface(
                        color = DeepCarbon.copy(alpha = 0.92f),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.dp, SunsetGold.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "FREE ROAM ONLINE",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = TextPrimary,
                                    )
                                    Text(
                                        text = "Real-time multiplayer, stunt jumps, LSPD chases & live squad voice chat.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                    )
                                }
                                if (profile != null) {
                                    Surface(
                                        color = ElevatedSlate,
                                        shape = RoundedCornerShape(12.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.DirectionsCar,
                                                contentDescription = null,
                                                tint = SunsetGold,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = VehicleType.fromRaw(profile.preferredVehicle).displayName,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = TextPrimary,
                                            )
                                        }
                                    }
                                }
                            }

                            if (isWide) {
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    QuickPlayButton(
                                        isBusy = isBusy,
                                        onClick = { viewModel.quickPlayMainSession() },
                                        modifier = Modifier.weight(1f),
                                    )
                                    OutlinedButton(
                                        onClick = { showCreateDialog = true },
                                        enabled = !isBusy,
                                        border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.7f)),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .height(54.dp)
                                            .testTag("create_session_button"),
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = null, tint = ElectricCyan)
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.create_session), color = ElectricCyan)
                                    }
                                }
                            } else {
                                QuickPlayButton(
                                    isBusy = isBusy,
                                    onClick = { viewModel.quickPlayMainSession() },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedButton(
                                    onClick = { showCreateDialog = true },
                                    enabled = !isBusy,
                                    border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.7f)),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("create_session_button"),
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, tint = ElectricCyan)
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.create_session), color = ElectricCyan)
                                }
                            }
                        }
                    }
                }

                // Public Sessions Section
                item {
                    Text(
                        text = stringResource(R.string.public_sessions_header),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                }

                when (val pub = publicSessionsState) {
                    is UiState.Loading -> {
                        item {
                            Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = SunsetGold)
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            Text(pub.message, color = ViceCoral, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    is UiState.Success -> {
                        if (pub.data.isEmpty()) {
                            item { EmptySessionsCard() }
                        } else {
                            items(pub.data, key = { "pub_${it.id}" }) { session ->
                                SessionCard(
                                    session = session,
                                    isBusy = isBusy,
                                    onJoin = { viewModel.joinAndEnterSession(session.id) },
                                )
                            }
                        }
                    }
                }

                // Crew Sessions Section
                val crewList = (crewSessionsState as? UiState.Success)?.data
                    ?.filter { it.visibility == SessionVisibility.CREW.name }
                    .orEmpty()
                if (crewList.isNotEmpty()) {
                    item {
                        Text(
                            text = stringResource(R.string.crew_sessions_header),
                            style = MaterialTheme.typography.titleMedium,
                            color = ElectricCyan,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                    items(crewList, key = { "crew_${it.id}" }) { session ->
                        SessionCard(
                            session = session,
                            isBusy = isBusy,
                            onJoin = { viewModel.joinAndEnterSession(session.id) },
                        )
                    }
                }

                item { Spacer(Modifier.height(24.dp)) }
            }
        }

        if (banner != null) {
            Snackbar(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(16.dp),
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

    if (showCreateDialog) {
        CreateSessionDialog(
            onDismiss = { showCreateDialog = false },
            onCreate = { name, vis, tod, district ->
                showCreateDialog = false
                viewModel.createAndEnterSession(name, vis, tod, district)
            },
        )
    }

    if (showProfileDialog && profile != null) {
        ProfileGarageDialog(
            profile = profile,
            onDismiss = { showProfileDialog = false },
            onSave = { name, colorHex, vehicle ->
                showProfileDialog = false
                viewModel.updateProfile(name, colorHex, vehicle)
            },
        )
    }
}

@Composable
private fun QuickPlayButton(
    isBusy: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = !isBusy,
        colors = ButtonDefaults.buttonColors(
            containerColor = SunsetGold,
            contentColor = MidnightAsphalt,
        ),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .height(54.dp)
            .testTag("quick_play_button"),
    ) {
        if (isBusy) {
            CircularProgressIndicator(Modifier.size(20.dp), color = MidnightAsphalt, strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
        } else {
            Icon(Icons.Filled.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = stringResource(R.string.quick_play_cta),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun SessionCard(
    session: GameSession,
    isBusy: Boolean,
    onJoin: () -> Unit,
) {
    val isPublic = session.visibility == SessionVisibility.PUBLIC.name
    val tod = TimeOfDay.fromRaw(session.timeOfDay)
    Surface(
        color = DeepCarbon.copy(alpha = 0.9f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, GlassBorder),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !isBusy) { onJoin() }
            .testTag("session_card_${session.id}"),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background((if (isPublic) MazeEmerald else ElectricCyan).copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isPublic) Icons.Filled.Public else Icons.Filled.Groups,
                        contentDescription = null,
                        tint = if (isPublic) MazeEmerald else ElectricCyan,
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(
                        text = session.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = session.districtFocus,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        Text("•", color = TextSecondary)
                        Icon(
                            imageVector = Icons.Filled.WbTwilight,
                            contentDescription = null,
                            tint = SunsetGold,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = tod.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = SunsetGold,
                        )
                    }
                }
            }

            Surface(
                color = ElevatedSlate,
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(
                    text = "${session.memberUids.size}/${session.maxPlayers}",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextPrimary,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun EmptySessionsCard() {
    Surface(
        color = DeepCarbon.copy(alpha = 0.85f),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, GlassBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Public,
                contentDescription = null,
                tint = TextSecondary,
                modifier = Modifier.size(36.dp),
            )
            Text(
                text = stringResource(R.string.empty_sessions_tip),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
            )
        }
    }
}

@Composable
private fun CreateSessionDialog(
    onDismiss: () -> Unit,
    onCreate: (String, SessionVisibility, TimeOfDay, String) -> Unit,
) {
    var name by remember { mutableStateOf("Los Santosh Cruise") }
    var visibility by remember { mutableStateOf(SessionVisibility.PUBLIC) }
    var timeOfDay by remember { mutableStateOf(TimeOfDay.GOLDEN_HOUR) }
    var district by remember { mutableStateOf("Downtown Maze") }
    val districts = listOf("Downtown Maze", "Vespucci Beach", "Vinewood Hills", "LSIA Stunt Park")

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepCarbon,
        title = { Text("Create Multiplayer Session", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 40) name = it },
                    label = { Text("Session Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("Visibility", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SessionVisibility.entries.forEach { vis ->
                        FilterChip(
                            selected = visibility == vis,
                            onClick = { visibility = vis },
                            label = { Text(vis.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SunsetGold.copy(alpha = 0.25f),
                                selectedLabelColor = SunsetGold,
                            ),
                        )
                    }
                }

                Text("Atmosphere", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(TimeOfDay.entries) { tod ->
                        FilterChip(
                            selected = timeOfDay == tod,
                            onClick = { timeOfDay = tod },
                            label = { Text(tod.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = ElectricCyan.copy(alpha = 0.25f),
                                selectedLabelColor = ElectricCyan,
                            ),
                        )
                    }
                }

                Text("Spawn District", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(districts) { d ->
                        FilterChip(
                            selected = district == d,
                            onClick = { district = d },
                            label = { Text(d) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, visibility, timeOfDay, district) },
                enabled = name.trim().length >= 2,
                colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = MidnightAsphalt),
            ) {
                Text("Launch")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        },
    )
}

@Composable
private fun ProfileGarageDialog(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onSave: (String, String, VehicleType) -> Unit,
) {
    var displayName by remember { mutableStateOf(profile.displayName) }
    var colorHex by remember { mutableStateOf(profile.avatarColor) }
    var vehicle by remember { mutableStateOf(VehicleType.fromRaw(profile.preferredVehicle)) }

    val colorChoices = listOf("#F5A623", "#FF4E50", "#00E5FF", "#2CE59B", "#A855F7", "#F8FAFC")
    val garageVehicles = listOf(VehicleType.BANSHEE, VehicleType.INFERNUS, VehicleType.BUFFALO, VehicleType.SANDKING, VehicleType.LSPD)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DeepCarbon,
        title = { Text("Callsign & Signature Garage", color = TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { if (it.length <= 40) displayName = it },
                    label = { Text("Driver Callsign") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("Paint Finish", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    colorChoices.forEach { hex ->
                        val c = Color(android.graphics.Color.parseColor(hex))
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (colorHex.equals(hex, ignoreCase = true)) 3.dp else 1.dp,
                                    color = if (colorHex.equals(hex, ignoreCase = true)) Color.White else GlassBorder,
                                    shape = CircleShape,
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }

                Text("Starter Vehicle", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(garageVehicles) { vt ->
                        FilterChip(
                            selected = vehicle == vt,
                            onClick = { vehicle = vt },
                            label = { Text(vt.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SunsetGold.copy(alpha = 0.25f),
                                selectedLabelColor = SunsetGold,
                            ),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(displayName, colorHex, vehicle) },
                enabled = displayName.trim().isNotEmpty(),
                colors = ButtonDefaults.buttonColors(containerColor = SunsetGold, contentColor = MidnightAsphalt),
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        },
    )
}
