package app.onlynazril.extension.tiktok.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View

import app.onlynazril.extension.tiktok.ui.theme.Tokens
import app.onlynazril.extension.tiktok.ui.theme.dp
import app.onlynazril.extension.tiktok.ui.theme.dpFloat

/**
 * The magnifier in the app bar.
 *
 * Drawn like the arrow and the chevron, with round ends and no font, so an imported face cannot
 * change its shape.
 */
class SearchIconView(context: Context) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        paint.setStyle(Paint.Style.STROKE)
        paint.setStrokeCap(Paint.Cap.ROUND)
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val size = context.dp(SIZE_DP)
        setMeasuredDimension(
            resolveSize(size, widthMeasureSpec),
            resolveSize(size, heightMeasureSpec),
        )
    }

    override fun onDraw(canvas: Canvas) {
        paint.setColor(if (isEnabled) Tokens.TEXT_PRIMARY else Tokens.TEXT_DISABLED)
        paint.setStrokeWidth(context.dpFloat(STROKE_DP))
        val scale = Math.min(width, height) / VIEWPORT
        canvas.drawCircle(CENTER_X * scale, CENTER_Y * scale, RADIUS * scale, paint)
        canvas.drawLine(
            HANDLE_X * scale,
            HANDLE_Y * scale,
            HANDLE_END_X * scale,
            HANDLE_END_Y * scale,
            paint,
        )
    }
}

private const val SIZE_DP = 20f
private const val STROKE_DP = 2f
private const val VIEWPORT = 24f
private const val CENTER_X = 10.5f
private const val CENTER_Y = 10.5f
private const val RADIUS = 6.4f
private const val HANDLE_X = 15.4f
private const val HANDLE_Y = 15.4f
private const val HANDLE_END_X = 19.6f
private const val HANDLE_END_Y = 19.6f
