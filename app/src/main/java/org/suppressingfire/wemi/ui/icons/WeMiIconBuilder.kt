package org.suppressingfire.wemi.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

private val ICON_INK = SolidColor(Color.Black)

/**
 * Clean-room first-party MIT vector icon DSL for WeMi Light Control.
 *
 * All icons share a uniform `24dp x 24dp` viewport (`2..22` optical safe area) and crisp
 * geometric rounded-stroke styling (`2.0f` default stroke, round caps & joins), completely
 * independent of third-party icon libraries.
 */
internal class WeMiIconScope(private val builder: ImageVector.Builder) {

    fun line(x1: Float, y1: Float, x2: Float, y2: Float, w: Float = 2f) {
        builder.path(
            stroke = ICON_INK,
            strokeLineWidth = w,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(x1, y1)
            lineTo(x2, y2)
        }
    }

    fun poly(vararg pts: Pair<Float, Float>, closed: Boolean = false, w: Float = 2f) {
        if (pts.isEmpty()) return
        builder.path(
            stroke = ICON_INK,
            strokeLineWidth = w,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(pts[0].first, pts[0].second)
            for (i in 1 until pts.size) {
                lineTo(pts[i].first, pts[i].second)
            }
            if (closed) close()
        }
    }

    fun circle(cx: Float, cy: Float, r: Float, w: Float = 2f) {
        builder.path(
            stroke = ICON_INK,
            strokeLineWidth = w,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(cx - r, cy)
            arcTo(r, r, 0f, false, true, cx + r, cy)
            arcTo(r, r, 0f, false, true, cx - r, cy)
            close()
        }
    }

    fun dot(cx: Float, cy: Float, r: Float = 1.25f) {
        builder.path(fill = ICON_INK, pathFillType = PathFillType.NonZero) {
            moveTo(cx - r, cy)
            arcTo(r, r, 0f, false, true, cx + r, cy)
            arcTo(r, r, 0f, false, true, cx - r, cy)
            close()
        }
    }

    /**
     * Draws a circular arc centered at ([cx], [cy]) with radius [r].
     * Angles are in degrees where `0f` = right (`+x`), `90f` = down (`+y`), `-90f` = up (`-y`),
     * and positive [sweepDeg] sweeps clockwise on screen.
     */
    fun arc(cx: Float, cy: Float, r: Float, startDeg: Float, sweepDeg: Float, w: Float = 2f) {
        val clamped = sweepDeg.coerceIn(-359.5f, 359.5f)
        val startRad = Math.toRadians(startDeg.toDouble())
        val endRad = Math.toRadians((startDeg + clamped).toDouble())
        val x1 = cx + (r * cos(startRad)).toFloat()
        val y1 = cy + (r * sin(startRad)).toFloat()
        val x2 = cx + (r * cos(endRad)).toFloat()
        val y2 = cy + (r * sin(endRad)).toFloat()
        val largeArc = abs(clamped) > 180f
        val positiveSweep = clamped > 0f
        builder.path(
            stroke = ICON_INK,
            strokeLineWidth = w,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(x1, y1)
            arcTo(r, r, 0f, largeArc, positiveSweep, x2, y2)
        }
    }

    fun roundRect(l: Float, t: Float, r: Float, b: Float, rad: Float = 2f, w: Float = 2f) {
        val cr = rad.coerceAtMost(minOf((r - l) / 2f, (b - t) / 2f)).coerceAtLeast(0f)
        builder.path(
            stroke = ICON_INK,
            strokeLineWidth = w,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(l + cr, t)
            lineTo(r - cr, t)
            if (cr > 0f) arcTo(cr, cr, 0f, false, true, r, t + cr)
            lineTo(r, b - cr)
            if (cr > 0f) arcTo(cr, cr, 0f, false, true, r - cr, b)
            lineTo(l + cr, b)
            if (cr > 0f) arcTo(cr, cr, 0f, false, true, l, b - cr)
            lineTo(l, t + cr)
            if (cr > 0f) arcTo(cr, cr, 0f, false, true, l + cr, t)
            close()
        }
    }

    fun strokePath(w: Float = 2f, block: PathBuilder.() -> Unit) {
        builder.path(
            stroke = ICON_INK,
            strokeLineWidth = w,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }

    fun fillPath(block: PathBuilder.() -> Unit) {
        builder.path(fill = ICON_INK, pathFillType = PathFillType.NonZero, pathBuilder = block)
    }
}

internal fun wemiIcon(
    name: String,
    autoMirror: Boolean = false,
    block: WeMiIconScope.() -> Unit
): ImageVector = ImageVector.Builder(
    name = "WeMi.$name",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f,
    autoMirror = autoMirror
).apply {
    WeMiIconScope(this).block()
}.build()
