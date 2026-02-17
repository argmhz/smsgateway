package dk.marz.smsgateway.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import dk.marz.smsgateway.R
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Custom indicator built from many small dots, denser near the edge. */
class DotIndicatorView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private data class Dot(val x: Float, val y: Float, val r: Float, val alpha: Int)
    private val dots = ArrayList<Dot>()

    private var colorResId = R.color.status_disconnected
    private var sizePx = 0f
    private var padPx = 0f

    /** Sets indicator state color. */
    fun setState(connected: Boolean, connecting: Boolean) {
        colorResId = when {
            connecting -> R.color.status_connecting
            connected -> R.color.status_connected
            else -> R.color.status_disconnected
        }
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        sizePx = min(w, h).toFloat()
        padPx = sizePx * 0.06f
        generateDots()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val baseColor = ContextCompat.getColor(context, colorResId)
        paint.color = baseColor
        for (d in dots) {
            paint.alpha = d.alpha
            canvas.drawCircle(d.x, d.y, d.r, paint)
        }
    }

    private fun generateDots() {
        dots.clear()
        val count = (sizePx * sizePx / 8f).toInt().coerceAtLeast(260)
        val radius = (sizePx / 2f) - padPx
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val rng = Random(42)
        repeat(count) {
            val angle = rng.nextFloat() * (Math.PI * 2).toFloat()
            val edgeBias = 3f
            val r = 1f - rng.nextFloat().pow(edgeBias)
            val dist = r * radius
            val x = cx + dist * cos(angle)
            val y = cy + dist * sin(angle)
            val t = dist / radius
            val alpha = (80 + (175 * t)).toInt().coerceIn(60, 255)
            val dotRadius = (sizePx * (0.008f + 0.018f * t)).coerceAtLeast(1.2f)
            dots.add(Dot(x, y, dotRadius, alpha))
        }
    }
}
