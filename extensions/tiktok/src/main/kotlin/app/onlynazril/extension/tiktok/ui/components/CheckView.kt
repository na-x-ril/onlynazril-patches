package app.onlynazril.extension.tiktok.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View

import app.onlynazril.extension.tiktok.ui.theme.Tokens
import app.onlynazril.extension.tiktok.ui.theme.dp
import app.onlynazril.extension.tiktok.ui.theme.dpFloat

/** The selected-option mark, drawn with round ends like the row chevron and the back arrow. */
class CheckView(context: Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()

    init {
        paint.setStyle(Paint.Style.STROKE)
        paint.setStrokeCap(Paint.Cap.ROUND)
        paint.setStrokeJoin(Paint.Join.ROUND)
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val size = context.dp(CHECK_SIZE_DP)
        setMeasuredDimension(
            resolveSize(size, widthMeasureSpec),
            resolveSize(size, heightMeasureSpec),
        )
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        val scale = Math.min(width, height) / CHECK_VIEWPORT
        path.reset()
        path.moveTo(CHECK_START_X * scale, CHECK_START_Y * scale)
        path.lineTo(CHECK_KNEE_X * scale, CHECK_KNEE_Y * scale)
        path.lineTo(CHECK_END_X * scale, CHECK_END_Y * scale)
        paint.setStrokeWidth(context.dpFloat(CHECK_STROKE_DP))
    }

    override fun onDraw(canvas: Canvas) {
        paint.setColor(if (isEnabled) Tokens.ACCENT else Tokens.TEXT_DISABLED)
        canvas.drawPath(path, paint)
    }
}

/** Kept public so the dialog can size the mark's slot to the mark. */
internal const val CHECK_SIZE_DP = 26f
private const val CHECK_STROKE_DP = 2.4f
private const val CHECK_VIEWPORT = 24f
private const val CHECK_START_X = 4.5f
private const val CHECK_START_Y = 12.5f
private const val CHECK_KNEE_X = 9.5f
private const val CHECK_KNEE_Y = 17.5f
private const val CHECK_END_X = 19.5f
private const val CHECK_END_Y = 6.5f
