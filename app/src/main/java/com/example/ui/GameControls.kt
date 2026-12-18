package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.LosSantoshWorld
import com.example.model.PlayerState
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.HudBacking
import com.example.ui.theme.MazeEmerald
import com.example.ui.theme.PoliceBlue
import com.example.ui.theme.PoliceRed
import com.example.ui.theme.SunsetGold
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.ViceCoral
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun LosSantoshRadar(
    playerX: Float,
    playerZ: Float,
    playerHeadingDeg: Float,
    remotePlayers: List<PlayerState>,
    localUid: String,
    wantedStars: Int,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = HudBacking,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, if (wantedStars > 0) PoliceRed else SunsetGold.copy(alpha = 0.65f)),
        modifier = modifier.size(116.dp),
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(14.dp))
        ) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val radarRange = 220f
            val scale = min(w, h) / (radarRange * 2f)

            fun worldToMap(wx: Float, wz: Float): Offset =
                Offset(cx + (wx - playerX) * scale, cy + (wz - playerZ) * scale)

            // Background land
            drawRect(color = Color(0xFF151C26))

            // Ocean strip west of -295
            val shoreScreenX = cx + (LosSantoshWorld.OCEAN_SHORE_X - playerX) * scale
            if (shoreScreenX > 0f) {
                drawRect(
                    color = Color(0xFF0E3A5A),
                    topLeft = Offset(0f, 0f),
                    size = Size(shoreScreenX.coerceAtMost(w), h),
                )
            }

            // Road avenues
            val roadColor = Color(0xFF3E4A5C)
            val roadW = (LosSantoshWorld.ROAD_HALF_WIDTH * 2f * scale).coerceAtLeast(3f)
            for (rx in LosSantoshWorld.nsRoads) {
                val sx = cx + (rx - playerX) * scale
                drawLine(roadColor, Offset(sx, 0f), Offset(sx, h), strokeWidth = roadW)
            }
            for (rz in LosSantoshWorld.ewRoads) {
                val sy = cy + (rz - playerZ) * scale
                drawLine(roadColor, Offset(0f, sy), Offset(w, sy), strokeWidth = roadW)
            }

            // Remote multiplayer blips
            for (rp in remotePlayers) {
                if (rp.userId == localUid) continue
                val pt = worldToMap(rp.x.toFloat(), rp.z.toFloat())
                val clamped = Offset(pt.x.coerceIn(6f, w - 6f), pt.y.coerceIn(6f, h - 6f))
                if (rp.talking) {
                    drawCircle(color = ElectricCyan.copy(alpha = 0.38f), radius = 9f, center = clamped)
                }
                val blipColor = try {
                    Color(android.graphics.Color.parseColor(rp.avatarColor))
                } catch (_: Exception) {
                    ElectricCyan
                }
                drawCircle(color = blipColor, radius = 4.5f, center = clamped)
            }

            // Wanted police pulse border indicator
            if (wantedStars > 0) {
                drawCircle(color = PoliceBlue.copy(alpha = 0.25f), radius = 14f, center = Offset(cx, cy))
            }

            // Local Player directional chevron at center
            rotate(degrees = playerHeadingDeg, pivot = Offset(cx, cy)) {
                val arrow = Path().apply {
                    moveTo(cx, cy - 8f)
                    lineTo(cx + 6f, cy + 6f)
                    lineTo(cx, cy + 3f)
                    lineTo(cx - 6f, cy + 6f)
                    close()
                }
                drawPath(arrow, color = SunsetGold)
            }
        }
    }
}

@Composable
fun SteeringTouchPad(
    onSteerChanged: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var steerValue by remember { mutableFloatStateOf(0f) }
    var padWidth by remember { mutableFloatStateOf(1f) }

    Surface(
        color = HudBacking,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, GlassBorder),
        modifier = modifier
            .width(190.dp)
            .height(74.dp)
            .onSizeChanged { padWidth = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val active = event.changes.firstOrNull { it.pressed }
                        if (active != null) {
                            active.consume()
                            val norm = ((active.position.x / padWidth) * 2f - 1f).coerceIn(-1f, 1f)
                            // Gentle center deadzone for straight-line stability
                            val adjusted = if (kotlin.math.abs(norm) < 0.08f) 0f else norm
                            steerValue = adjusted
                            onSteerChanged(adjusted)
                        } else if (steerValue != 0f) {
                            steerValue = 0f
                            onSteerChanged(0f)
                        }
                    }
                }
            }
            .testTag("steering_touch_pad"),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cy = size.height * 0.5f
                val cx = size.width * 0.5f
                // Track bar
                drawLine(
                    color = Color(0x44FFFFFF),
                    start = Offset(22f, cy),
                    end = Offset(size.width - 22f, cy),
                    strokeWidth = 6f,
                )
                // Center tick
                drawLine(
                    color = SunsetGold.copy(alpha = 0.6f),
                    start = Offset(cx, cy - 12f),
                    end = Offset(cx, cy + 12f),
                    strokeWidth = 3f,
                )
                // Thumb knob
                val knobX = cx + steerValue * (size.width * 0.5f - 28f)
                drawCircle(
                    color = if (steerValue == 0f) SunsetGold else ElectricCyan,
                    radius = 18f,
                    center = Offset(knobX, cy),
                )
            }
            Text(
                text = "◀",
                color = TextPrimary.copy(alpha = 0.65f),
                fontSize = 14.sp,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 10.dp),
            )
            Text(
                text = "▶",
                color = TextPrimary.copy(alpha = 0.65f),
                fontSize = 14.sp,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 10.dp),
            )
        }
    }
}

@Composable
fun AnalogThumbstick(
    onMoveChanged: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var knobOffset by remember { mutableStateOf(Offset.Zero) }
    var radiusPx by remember { mutableFloatStateOf(1f) }

    Box(
        modifier = modifier
            .size(124.dp)
            .clip(CircleShape)
            .background(HudBacking)
            .border(1.5.dp, GlassBorder, CircleShape)
            .onSizeChanged { radiusPx = (it.width * 0.5f).coerceAtLeast(1f) }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val active = event.changes.firstOrNull { it.pressed }
                        if (active != null) {
                            active.consume()
                            val center = Offset(radiusPx, radiusPx)
                            val delta = active.position - center
                            val maxR = radiusPx * 0.72f
                            val dist = sqrt(delta.x * delta.x + delta.y * delta.y)
                            val clamped = if (dist > maxR && dist > 0.01f) {
                                Offset(delta.x / dist * maxR, delta.y / dist * maxR)
                            } else {
                                delta
                            }
                            knobOffset = clamped
                            onMoveChanged(
                                (clamped.x / maxR).coerceIn(-1f, 1f),
                                (-clamped.y / maxR).coerceIn(-1f, 1f),
                            )
                        } else if (knobOffset != Offset.Zero) {
                            knobOffset = Offset.Zero
                            onMoveChanged(0f, 0f)
                        }
                    }
                }
            }
            .testTag("walk_analog_stick"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.5f, size.height * 0.5f)
            drawCircle(
                color = Color(0x28FFFFFF),
                radius = size.minDimension * 0.34f,
                center = c,
            )
            drawCircle(
                color = SunsetGold,
                radius = 22.dp.toPx(),
                center = c + knobOffset,
            )
        }
    }
}

@Composable
fun TouchHoldActionButton(
    label: String,
    accentColor: Color,
    tag: String,
    onPressedChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var pressed by remember { mutableStateOf(false) }

    Surface(
        color = if (pressed) accentColor.copy(alpha = 0.85f) else HudBacking,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.5.dp, if (pressed) Color.White else accentColor.copy(alpha = 0.8f)),
        modifier = modifier
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val isDown = event.changes.any { it.pressed }
                        if (isDown) {
                            event.changes.forEach { if (it.pressed) it.consume() }
                        }
                        if (isDown != pressed) {
                            pressed = isDown
                            onPressedChanged(isDown)
                        }
                    }
                }
            }
            .testTag(tag),
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (pressed) Color(0xFF0A0E14) else accentColor,
            )
        }
    }
}
