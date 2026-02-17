package dk.marz.smsgateway.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import dk.marz.smsgateway.R

/** Draws a subtle repeating "sms" text pattern as background. */
class SmsPatternView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    /** Draws the pattern across the entire canvas. */
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(ContextCompat.getColor(context, R.color.surface))
        val color = ContextCompat.getColor(context, R.color.pattern_ink)
        paint.color = color
        paint.alpha = 20
        paint.textSize = 28f * resources.displayMetrics.scaledDensity
        paint.isFakeBoldText = true

        val stepX = 150f * resources.displayMetrics.density
        val stepY = 100f * resources.displayMetrics.density

        canvas.save()
        canvas.rotate(-12f, width / 2f, height / 2f)
        var y = -height.toFloat()
        while (y < height * 2f) {
            var x = -width.toFloat()
            while (x < width * 2f) {
                canvas.drawText("sms", x, y, paint)
                x += stepX
            }
            y += stepY
        }
        canvas.restore()
    }
}
