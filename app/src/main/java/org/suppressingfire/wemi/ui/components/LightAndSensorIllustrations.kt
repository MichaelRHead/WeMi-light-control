package org.suppressingfire.wemi.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import org.suppressingfire.wemi.ui.theme.WemoMotionCyan

/**
 * Redesigned WeMi Motion Radar Sensor illustration with deep sapphire/teal lens aperture
 * and glowing electric cyan radar rings.
 */
@Composable
fun MotionSensorIllustration(
    isReachable: Boolean,
    isOn: Boolean = true,
    isScanning: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isOffline = !isScanning && !isReachable
    val alphaVal = when {
        isScanning -> 0.85f
        isReachable -> 1f
        else -> 0.55f
    }
    Canvas(
        modifier = modifier
            .size(width = 58.dp, height = 74.dp)
            .alpha(alphaVal)
    ) {
        val w = size.width
        val h = size.height

        drawOval(
            color = Color(0x2E0E7490),
            topLeft = Offset(w * 0.12f, h * 0.85f),
            size = Size(w * 0.76f, h * 0.08f)
        )

        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(Color(0xFFFFFFFF), Color(0xFFE2E8F0), Color(0xFFCBD5E1)),
                startY = h * 0.14f,
                endY = h * 0.86f
            ),
            topLeft = Offset(w * 0.14f, h * 0.14f),
            size = Size(w * 0.72f, h * 0.72f),
            cornerRadius = CornerRadius(w * 0.28f, w * 0.28f)
        )

        drawRoundRect(
            color = when {
                isScanning -> StatusScanningBlue.copy(alpha = 0.65f)
                isOffline -> DisconnectedRed.copy(alpha = 0.7f)
                else -> Color(0xFF0891B2).copy(alpha = 0.45f)
            },
            topLeft = Offset(w * 0.14f, h * 0.14f),
            size = Size(w * 0.72f, h * 0.72f),
            cornerRadius = CornerRadius(w * 0.28f, w * 0.28f),
            style = Stroke(
                width = w * 0.028f,
                pathEffect = if (isOffline) PathEffect.dashPathEffect(floatArrayOf(w * 0.08f, w * 0.06f), 0f) else null
            )
        )

        val lensCenter = Offset(w * 0.50f, h * 0.46f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = when {
                    isScanning -> listOf(Color(0xFF38BDF8), StatusScanningBlue, Color(0xFF0369A1))
                    isReachable -> listOf(Color(0xFF22D3EE), Color(0xFF0891B2), Color(0xFF0F4C81))
                    else -> listOf(Color(0xFF94A3B8), Color(0xFF64748B), Color(0xFF475569))
                },
                center = Offset(lensCenter.x - w * 0.04f, lensCenter.y - h * 0.03f),
                radius = w * 0.22f
            ),
            radius = w * 0.20f,
            center = lensCenter
        )

        drawCircle(
            color = Color.White.copy(alpha = 0.45f),
            radius = w * 0.12f,
            center = lensCenter,
            style = Stroke(width = w * 0.02f)
        )
        drawCircle(
            color = if (isReachable || isScanning) WemoMotionCyan else Color(0xFFCBD5E1),
            radius = w * 0.045f,
            center = lensCenter
        )

        drawLine(
            color = when {
                isScanning -> StatusScanningBlue
                isReachable -> Color(0xFF0891B2)
                else -> Color(0xFF94A3B8)
            },
            start = Offset(w * 0.36f, h * 0.74f),
            end = Offset(w * 0.64f, h * 0.74f),
            strokeWidth = w * 0.04f,
            cap = StrokeCap.Round
        )

        if (isScanning || isOffline) {
            drawDeviceStateCornerBadge(
                isReachable = isReachable,
                isOn = isOn,
                badgeCenter = Offset(w * 0.80f, h * 0.78f),
                badgeRadius = w * 0.15f,
                isScanning = isScanning
            )
        }
    }
}

/**
 * WeMi Smart Dimmable Bulb / Dimmer illustration with four distinct states:
 * - Reachable & ON: Luminous cyan-white globe with radial glow, lit filament arc, and emerald ON badge.
 * - Reachable & OFF: Crisp smoke-slate glass globe with unlit filament and dark charcoal OFF badge.
 * - Scanning: Calm neutral glass globe with solid sky-blue outline and sky-blue radar corner badge.
 * - Disconnected: Faded silhouette with dashed red dome outline and red offline badge.
 */
@Composable
fun LightbulbIllustration(
    isReachable: Boolean,
    isOn: Boolean,
    brightness: Int,
    isScanning: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isOffline = !isScanning && !isReachable
    val isLitOn = !isScanning && isReachable && isOn
    val isStandbyOff = !isScanning && isReachable && !isOn
    val alphaVal = when {
        isScanning -> 0.85f
        isReachable -> 1f
        else -> 0.55f
    }
    Canvas(
        modifier = modifier
            .size(width = 58.dp, height = 74.dp)
            .alpha(alphaVal)
    ) {
        val w = size.width
        val h = size.height
        val glowFactor = if (isLitOn) (brightness / 100f).coerceIn(0.2f, 1f) else 0f

        if (glowFactor > 0f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFF22D3EE).copy(alpha = 0.32f * glowFactor), Color.Transparent),
                    center = Offset(w * 0.50f, h * 0.32f),
                    radius = w * 0.48f
                ),
                radius = w * 0.48f,
                center = Offset(w * 0.50f, h * 0.32f)
            )
        }

        val baseLeft = w * 0.36f
        val baseTop = h * 0.72f
        val baseW = w * 0.28f
        val baseH = h * 0.16f
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color(0xFF64748B), Color(0xFFCBD5E1), Color(0xFF475569)),
                startX = baseLeft,
                endX = baseLeft + baseW
            ),
            topLeft = Offset(baseLeft, baseTop),
            size = Size(baseW, baseH),
            cornerRadius = CornerRadius(w * 0.04f, w * 0.04f)
        )
        for (i in 1..3) {
            val ty = baseTop + (baseH * i / 4f)
            drawLine(
                color = Color(0xFF334155),
                start = Offset(baseLeft, ty),
                end = Offset(baseLeft + baseW, ty),
                strokeWidth = w * 0.022f
            )
        }
        drawOval(
            color = Color(0xFF0F172A),
            topLeft = Offset(w * 0.41f, h * 0.86f),
            size = Size(w * 0.18f, h * 0.05f)
        )

        val neckPath = Path().apply {
            moveTo(w * 0.24f, h * 0.45f)
            lineTo(w * 0.76f, h * 0.45f)
            lineTo(w * 0.65f, h * 0.73f)
            lineTo(w * 0.35f, h * 0.73f)
            close()
        }
        drawPath(
            path = neckPath,
            brush = Brush.horizontalGradient(
                colors = if (isStandbyOff) {
                    listOf(StandbySlateMid, Color(0xFF64748B), StandbySlateDark)
                } else {
                    listOf(Color(0xFFCBD5E1), Color(0xFFF8FAFC), Color(0xFF94A3B8))
                },
                startX = w * 0.24f,
                endX = w * 0.76f
            )
        )

        drawLine(
            color = when {
                isScanning -> StatusScanningBlue.copy(alpha = 0.75f)
                isOffline -> Color(0xFF94A3B8)
                glowFactor > 0f -> Color(0xFF06B6D4)
                else -> PowerOffDarkGray
            },
            start = Offset(w * 0.27f, h * 0.52f),
            end = Offset(w * 0.73f, h * 0.52f),
            strokeWidth = w * 0.052f,
            cap = StrokeCap.Round
        )

        val domeRect = Rect(left = w * 0.18f, top = h * 0.08f, right = w * 0.82f, bottom = h * 0.59f)
        drawOval(
            brush = Brush.radialGradient(
                colors = when {
                    glowFactor > 0f -> listOf(Color(0xFFFFFFFF), Color(0xFFE0F7FA), Color(0xFF67E8F9))
                    isScanning -> listOf(Color(0xFFF0F9FF), Color(0xFFE0F2FE), Color(0xFFBAE6FD))
                    isStandbyOff -> listOf(Color(0xFFE2E8F0), Color(0xFFCBD5E1), Color(0xFF94A3B8))
                    else -> listOf(Color(0xFFF8FAFC), Color(0xFFE2E8F0), Color(0xFFCBD5E1))
                },
                center = Offset(w * 0.45f, h * 0.28f),
                radius = w * 0.38f
            ),
            topLeft = domeRect.topLeft,
            size = domeRect.size
        )

        if (isLitOn) {
            drawArc(
                color = Color(0xFF0891B2).copy(alpha = 0.7f),
                startAngle = 200f,
                sweepAngle = 140f,
                useCenter = false,
                topLeft = Offset(w * 0.34f, h * 0.22f),
                size = Size(w * 0.32f, h * 0.22f),
                style = Stroke(width = w * 0.035f, cap = StrokeCap.Round)
            )
        } else if (isStandbyOff) {
            drawLine(
                color = StandbySlateMid,
                start = Offset(w * 0.42f, h * 0.46f),
                end = Offset(w * 0.42f, h * 0.30f),
                strokeWidth = w * 0.028f,
                cap = StrokeCap.Round
            )
            drawLine(
                color = StandbySlateMid,
                start = Offset(w * 0.58f, h * 0.46f),
                end = Offset(w * 0.58f, h * 0.30f),
                strokeWidth = w * 0.028f,
                cap = StrokeCap.Round
            )
            drawArc(
                color = StandbySlateDark,
                startAngle = 190f,
                sweepAngle = 160f,
                useCenter = false,
                topLeft = Offset(w * 0.38f, h * 0.23f),
                size = Size(w * 0.24f, h * 0.16f),
                style = Stroke(width = w * 0.032f, cap = StrokeCap.Round)
            )
        }

        drawOval(
            color = when {
                isScanning -> StatusScanningBlue.copy(alpha = 0.65f)
                isOffline -> DisconnectedRed.copy(alpha = 0.7f)
                glowFactor > 0f -> Color(0xFF06B6D4).copy(alpha = 0.55f)
                else -> StandbySlateLight
            },
            topLeft = domeRect.topLeft,
            size = domeRect.size,
            style = Stroke(
                width = w * 0.026f,
                pathEffect = if (isOffline) PathEffect.dashPathEffect(floatArrayOf(w * 0.08f, w * 0.06f), 0f) else null
            )
        )

        drawDeviceStateCornerBadge(
            isReachable = isReachable,
            isOn = isOn,
            badgeCenter = Offset(w * 0.80f, h * 0.78f),
            badgeRadius = w * 0.15f,
            isScanning = isScanning
        )
    }
}
