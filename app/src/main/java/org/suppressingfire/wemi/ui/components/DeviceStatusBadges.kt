package org.suppressingfire.wemi.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.suppressingfire.wemi.ui.theme.WemoGreenDark
import org.suppressingfire.wemi.ui.theme.WemoGreenPrimary
import org.suppressingfire.wemi.ui.theme.WemoGreenSoft

internal val StatusOfflineRed = Color(0xFFDC2626)
internal val StatusOfflineSoftBg = Color(0xFFFEF2F2)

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
