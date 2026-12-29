package app.onlynazril.extension.tiktok.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View

import app.onlynazril.extension.tiktok.ui.theme.Tokens
import app.onlynazril.extension.tiktok.ui.theme.dp
import app.onlynazril.extension.tiktok.ui.theme.dpFloat

/**
 * Right chevron for a row that opens a page.
 * <p>
 * Drawn with round ends so it keeps its shape whatever font is imported.
 */
class ChevronView(context: Context) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    init {
        paint.setStyle(Paint.Style.STROKE)
        paint.setStrokeCap(Paint.Cap.ROUND)
        paint.setStrokeJoin(Paint.Join.ROUND)
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val size = context.dp(SIZE_DP)
        setMeasuredDimension(
            resolveSize(size, widthMeasureSpec),
            resolveSize(size, heightMeasureSpec),
        )
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        val scale = Math.min(width, height) / VIEWPORT
        path.reset()
        path.moveTo(START_X * scale, TOP_Y * scale)
        path.lineTo(POINT_X * scale, MIDDLE_Y * scale)
        path.lineTo(START_X * scale, BOTTOM_Y * scale)
        paint.setStrokeWidth(context.dpFloat(STROKE_DP))
    }

    override fun onDraw(canvas: Canvas) {
        paint.setColor(if (isEnabled) Tokens.TEXT_SECONDARY else Tokens.TEXT_DISABLED)
        canvas.drawPath(path, paint)
    }
}

private const val SIZE_DP = 20f
private const val STROKE_DP = 2f
private const val VIEWPORT = 24f
private const val START_X = 8.5f
private const val POINT_X = 15.5f
private const val TOP_Y = 5f
private const val MIDDLE_Y = 12f
private const val BOTTOM_Y = 19f
