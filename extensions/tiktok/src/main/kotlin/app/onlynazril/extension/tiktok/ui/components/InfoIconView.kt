package app.onlynazril.extension.tiktok.ui.components

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.view.View

import app.onlynazril.extension.tiktok.ui.theme.Fonts
import app.onlynazril.extension.tiktok.ui.theme.Tokens
import app.onlynazril.extension.tiktok.ui.theme.dp
import app.onlynazril.extension.tiktok.ui.theme.dpFloat

/**
 * The information mark in the app bar: an "i" inside a circle.
 * <p>
 * Drawn rather than set as text so the circle keeps its shape whatever font is imported, the same
 * reason the arrow, the chevron and the magnifier are drawn. The glyph is the one part that is text,
 * and it takes the screen's own face through {@link Fonts}: a hand-built "i" reads as a bar with a
 * dot at this size, and a hard-coded serif would disagree with every other line on the screen.
 */
class InfoIconView(context: Context) : View(context) {

    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glyph = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        stroke.setStyle(Paint.Style.STROKE)
        stroke.setStrokeWidth(context.dpFloat(STROKE_DP))
        glyph.setStyle(Paint.Style.FILL)
        glyph.setTextAlign(Paint.Align.CENTER)
        glyph.setTypeface(Fonts.face(true))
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
        val color = if (isEnabled) Tokens.TEXT_SECONDARY else Tokens.TEXT_DISABLED
        val scale = Math.min(width, height) / VIEWPORT
        stroke.setColor(color)
        canvas.drawCircle(CENTER * scale, CENTER * scale, RADIUS * scale, stroke)

        // The glyph is measured in pixels and centred by its own box, so it stays inside the circle
        // whatever size the bar gives this view.
        glyph.setColor(color)
        glyph.setTextSize(12f * scale)
        val baseline = CENTER * scale - (glyph.descent() + glyph.ascent()) / 2f
        canvas.drawText("i", CENTER * scale, baseline, glyph)
    }
}

private const val SIZE_DP = 20f
private const val STROKE_DP = 1.6f
private const val VIEWPORT = 24f
private const val CENTER = 12f
private const val RADIUS = 9f
