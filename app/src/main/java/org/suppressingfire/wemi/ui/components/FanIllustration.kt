package org.suppressingfire.wemi.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import org.suppressingfire.wemi.ui.theme.WemoGreenTop

/**
 * Custom Canvas illustration of a Multi-Blade Room / Ceiling Fan with protective grille and stand.
 * Supports 3 distinct visual states:
 * 1. ON (`isReachable && isOn`): Animated spinning aerodynamic blades, cyan airflow aura, illuminated cyan hub LED,
 *    and emerald ON corner badge.
 * 2. OFF — Accessible Standby (`isReachable && !isOn`): Full-opacity stationary brushed-steel blades inside a crisp
 *    dark-slate grille, warm amber standby LED in the center motor hub, and dark-slate/amber "O" OFF corner badge.
 * 3. Disconnected (`!isReachable`): Muted gray shroud with dashed red border and red "X" corner badge.
 */
@Composable
fun FanIllustration(
    isReachable: Boolean,
    isOn: Boolean,
    isScanning: Boolean = false,
    modifier: Modifier = Modifier
) {
    val isOffline = !isScanning && !isReachable
    val activeSpin = !isScanning && isReachable && isOn
    val canvasAlpha = when {
        isScanning -> 0.85f
        isReachable -> 1.0f
        else -> 0.55f
    }

    val fanBladeAngleState = if (activeSpin) {
        val infiniteTransition = rememberInfiniteTransition(label = "fanSpinTransition")
        infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "fanBladeAngle"
        )
    } else {
        null
    }

    Canvas(
        modifier = modifier
            .size(width = 62.dp, height = 78.dp)
            .alpha(canvasAlpha)
    ) {
        val w = size.width
        val h = size.height
        val fanCenter = Offset(w * 0.50f, h * 0.41f)
        val shroudRadius = w * 0.36f

        if (activeSpin) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x5022D3EE), Color(0x220284C7), Color.Transparent),
                    center = fanCenter,
                    radius = w * 0.54f
                ),
                radius = w * 0.54f,
                center = fanCenter
            )
        }

        drawRoundRect(
            color = if (!isOffline) StandbySlateMid else Color(0xFF94A3B8),
            topLeft = Offset(w * 0.44f, h * 0.66f),
            size = Size(w * 0.12f, h * 0.18f),
            cornerRadius = CornerRadius(w * 0.03f, w * 0.03f)
        )
        drawRoundRect(
            color = if (!isOffline) StandbySlateDark else Color(0xFF94A3B8),
            topLeft = Offset(w * 0.24f, h * 0.80f),
            size = Size(w * 0.52f, h * 0.09f),
            cornerRadius = CornerRadius(w * 0.045f, w * 0.045f)
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = when {
                    isScanning -> listOf(Color(0xFFE0F2FE), Color(0xFFCBD5E1))
                    isOffline -> listOf(Color(0xFFF1F5F9), Color(0xFFE2E8F0))
                    activeSpin -> listOf(Color(0xFF0F2942), Color(0xFF082F49))
                    else -> listOf(Color(0xFF1E293B), Color(0xFF0F172A))
                },
                center = fanCenter,
                radius = shroudRadius
            ),
            radius = shroudRadius,
            center = fanCenter
        )

        drawCircle(
            color = if (activeSpin) Color(0xFF38BDF8).copy(alpha = 0.28f) else Color(0xFF475569).copy(alpha = 0.45f),
            radius = shroudRadius * 0.68f,
            center = fanCenter,
            style = Stroke(width = w * 0.015f)
        )

        val bladeColor = when {
            isScanning -> Color(0xFF64748B)
            isOffline -> Color(0xFFCBD5E1)
            activeSpin -> Color(0xFF67E8F9)
            else -> Color(0xFF94A3B8)
        }
        val effectiveRotation = fanBladeAngleState?.value ?: 18f
        for (i in 0 until 4) {
            rotate(degrees = effectiveRotation + (i * 90f), pivot = fanCenter) {
                drawOval(
                    color = bladeColor,
                    topLeft = Offset(fanCenter.x - w * 0.065f, fanCenter.y - shroudRadius * 0.82f),
                    size = Size(w * 0.13f, shroudRadius * 0.68f)
                )
            }
        }

        drawCircle(
            color = when {
                isScanning -> StatusScanningBlue.copy(alpha = 0.65f)
                isOffline -> DisconnectedRed.copy(alpha = 0.70f)
                activeSpin -> WemoGreenTop
                else -> StandbySlateLight
            },
            radius = shroudRadius,
            center = fanCenter,
            style = Stroke(
                width = w * 0.038f,
                pathEffect = if (isOffline) PathEffect.dashPathEffect(floatArrayOf(w * 0.08f, w * 0.06f), 0f) else null
            )
        )

        drawCircle(
            color = if (!isOffline) StandbySlateDark else Color(0xFF94A3B8),
            radius = w * 0.095f,
            center = fanCenter
        )
        when {
            activeSpin -> drawCircle(color = WemoGreenTop, radius = w * 0.045f, center = fanCenter)
            isScanning -> drawCircle(color = StatusScanningBlue, radius = w * 0.040f, center = fanCenter)
            isReachable -> drawCircle(color = StandbySlateLight, radius = w * 0.036f, center = fanCenter)
            else -> drawCircle(color = DisconnectedRed, radius = w * 0.036f, center = fanCenter)
        }

        drawDeviceStateCornerBadge(
            isReachable = isReachable,
            isOn = isOn,
            badgeCenter = Offset(w * 0.80f, h * 0.78f),
            badgeRadius = w * 0.15f,
            isScanning = isScanning
        )
    }
}
