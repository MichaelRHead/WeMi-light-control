package org.suppressingfire.wemi.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.suppressingfire.wemi.ui.theme.WemoGreenDark
import org.suppressingfire.wemi.ui.theme.WemoGreenPrimary
import org.suppressingfire.wemi.ui.theme.WemoGreenSoft

internal val StatusOfflineRed = Color(0xFFDC2626)
internal val StatusOfflineSoftBg = Color(0xFFFEF2F2)
internal val StatusScanningBlue = Color(0xFF0284C7)
internal val StatusScanningSoftBg = Color(0xFFF0F9FF)
internal val StatusScanningTrack = Color(0xFFBAE6FD)

/**
 * Calm sky-blue scanning pill shown while WeMi is starting up, reconnecting a Wi-Fi Home,
 * or actively checking a switch over the local network (replacing scary red "Not Detected"
 * badges until a probe actually times out).
 */
@Composable
fun ScanningStatePill(
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = StatusScanningSoftBg,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(0.9.dp, StatusScanningBlue.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
        ) {
            CircularProgressIndicator(
                strokeWidth = 1.6.dp,
                color = StatusScanningBlue,
                trackColor = StatusScanningTrack,
                modifier = Modifier.size(10.dp)
            )
            Text(
                text = label,
                color = StatusScanningBlue,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}

/**
 * 64dp circular Scanning / Checking indicator displayed in place of the Power or Disconnected
 * ring while a switch is undergoing initial startup or reconnect scanning.
 */
@Composable
fun ScanningRingButton(
    deviceName: String,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "scanningRingSpin")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "scanningSpinAngle"
    )
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(64.dp)
            .semantics {
                role = Role.Button
                contentDescription = "Scanning $deviceName on local network"
                stateDescription = "Checking status"
            }
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = false, radius = 32.dp),
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(58.dp)) {
            val strokeW = 3.2.dp.toPx()
            val radius = (size.minDimension - strokeW) / 2f
            val center = Offset(size.width / 2f, size.height / 2f)

            drawCircle(
                color = StatusScanningSoftBg,
                radius = radius,
                center = center
            )
            drawCircle(
                color = StatusScanningTrack,
                radius = radius,
                center = center,
                style = Stroke(width = strokeW)
            )
            drawArc(
                color = StatusScanningBlue,
                startAngle = spinAngle,
                sweepAngle = 105f,
                useCenter = false,
                topLeft = Offset(strokeW / 2f, strokeW / 2f),
                size = Size(size.width - strokeW, size.height - strokeW),
                style = Stroke(width = strokeW * 1.15f, cap = StrokeCap.Round)
            )
            drawScanningSymbol(
                color = StatusScanningBlue,
                center = center,
                radius = radius * 0.40f,
                strokeWidth = 2.4.dp.toPx()
            )
        }
    }
}

/**
 * Disconnected status pill displayed on unreachable switch rows and Home Screen widget pickers.
 */
@Composable
fun OfflineStatePill(
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = StatusOfflineSoftBg,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(0.9.dp, StatusOfflineRed.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
        ) {
            Icon(
                imageVector = Icons.Default.WifiOff,
                contentDescription = null,
                tint = StatusOfflineRed,
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = label,
                color = StatusOfflineRed,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}

/**
 * Power state badge displayed on reachable devices:
 * - ON: Glowing emerald/cyan pill with IEC "I/O" active power icon
 * - OFF: Crisp light-gray pill with very dark gray border, text, and the same IEC "I/O" power icon
 */
@Composable
fun PowerStatePill(
    isOn: Boolean,
    label: String,
    modifier: Modifier = Modifier
) {
    val bgColor = if (isOn) WemoGreenSoft else Color(0xFFE5E7EB)
    val borderColor = if (isOn) WemoGreenPrimary.copy(alpha = 0.45f) else PowerOffDarkGray.copy(alpha = 0.55f)
    val contentColor = if (isOn) WemoGreenDark else PowerOffIconDarkGray
    val iconColor = if (isOn) WemoGreenDark else PowerOffIconDarkGray

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(6.dp),
        border = BorderStroke(0.9.dp, borderColor),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
        ) {
            Canvas(modifier = Modifier.size(10.dp)) {
                drawIecPowerSymbol(
                    color = iconColor,
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = size.minDimension * 0.40f,
                    strokeWidth = 1.6.dp.toPx()
                )
            }
            Text(
                text = label,
                color = contentColor,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
    }
}
