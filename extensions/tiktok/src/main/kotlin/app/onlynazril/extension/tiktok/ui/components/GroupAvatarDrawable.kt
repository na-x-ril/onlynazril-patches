package app.onlynazril.extension.tiktok.ui.components

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable

import app.onlynazril.extension.tiktok.ui.theme.Tokens

private const val GLYPH_VIEWPORT = 24f
private const val GLYPH_SCALE = 0.64f

/**
 * Default group chat avatar: dark neutral container plus the group-rounded glyph from
 * `.local/assets/group.svg`, flattened to path commands so the extension needs no resources.
 */
internal class GroupAvatarDrawable : Drawable() {
    private val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Tokens.GROUP_AVATAR_BACKGROUND
        style = Paint.Style.FILL
    }
    private val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Tokens.GROUP_AVATAR_GLYPH
        style = Paint.Style.FILL
    }

    override fun draw(canvas: Canvas) {
        val bounds = bounds
        if (bounds.isEmpty || bounds.width() <= 0 || bounds.height() <= 0) return
        canvas.drawRect(bounds, backgroundPaint)

        val box = minOf(bounds.width(), bounds.height()) * GLYPH_SCALE
        val scale = box / GLYPH_VIEWPORT
        canvas.save()
        canvas.translate(
            bounds.left + (bounds.width() - box) / 2f,
            bounds.top + (bounds.height() - box) / 2f,
        )
        canvas.scale(scale, scale)
        canvas.drawPath(GROUP_GLYPH, glyphPaint)
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) {
        backgroundPaint.alpha = alpha
        glyphPaint.alpha = alpha
        invalidateSelf()
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        backgroundPaint.colorFilter = colorFilter
        glyphPaint.colorFilter = colorFilter
        invalidateSelf()
    }

    @Deprecated("Deprecated in Android; kept for Drawable compatibility.")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT

    private companion object {
        val GROUP_GLYPH: Path = Path().apply {
            moveTo(1.000f, 17.200f)
            quadTo(1.000f, 16.350f, 1.438f, 15.638f)
            quadTo(1.876f, 14.926f, 2.600f, 14.550f)
            quadTo(4.150f, 13.775f, 5.750f, 13.388f)
            quadTo(7.350f, 13.001f, 9.000f, 13.000f)
            quadTo(10.650f, 12.999f, 12.250f, 13.388f)
            quadTo(13.850f, 13.777f, 15.400f, 14.550f)
            quadTo(16.125f, 14.925f, 16.563f, 15.638f)
            quadTo(17.001f, 16.351f, 17.000f, 17.200f)
            lineTo(17.000f, 18.000f)
            quadTo(17.000f, 18.825f, 16.413f, 19.413f)
            quadTo(15.826f, 20.001f, 15.000f, 20.000f)
            lineTo(3.000f, 20.000f)
            quadTo(2.175f, 20.000f, 1.588f, 19.413f)
            quadTo(1.001f, 18.826f, 1.000f, 18.000f)
            close()
            moveTo(18.450f, 20.000f)
            quadTo(18.725f, 19.550f, 18.863f, 19.038f)
            quadTo(19.001f, 18.526f, 19.000f, 18.000f)
            lineTo(19.000f, 17.000f)
            quadTo(19.000f, 15.900f, 18.388f, 14.887f)
            quadTo(17.776f, 13.874f, 16.650f, 13.150f)
            quadTo(17.925f, 13.300f, 19.050f, 13.663f)
            quadTo(20.175f, 14.026f, 21.150f, 14.550f)
            quadTo(22.050f, 15.050f, 22.525f, 15.662f)
            quadTo(23.000f, 16.274f, 23.000f, 17.000f)
            lineTo(23.000f, 18.000f)
            quadTo(23.000f, 18.825f, 22.413f, 19.413f)
            quadTo(21.826f, 20.001f, 21.000f, 20.000f)
            close()
            moveTo(6.175f, 10.825f)
            quadTo(5.000f, 9.650f, 5.000f, 8.000f)
            quadTo(5.000f, 6.350f, 6.175f, 5.175f)
            quadTo(7.350f, 4.000f, 9.000f, 4.000f)
            quadTo(10.650f, 4.000f, 11.825f, 5.175f)
            quadTo(13.000f, 6.350f, 13.000f, 8.000f)
            quadTo(13.000f, 9.650f, 11.825f, 10.825f)
            quadTo(10.650f, 12.000f, 9.000f, 12.000f)
            quadTo(7.350f, 12.000f, 6.175f, 10.825f)
            moveTo(17.825f, 10.825f)
            quadTo(16.650f, 12.000f, 15.000f, 12.000f)
            quadTo(14.725f, 12.000f, 14.300f, 11.938f)
            quadTo(13.875f, 11.876f, 13.600f, 11.800f)
            quadTo(14.275f, 11.000f, 14.638f, 10.025f)
            quadTo(15.001f, 9.050f, 15.000f, 8.000f)
            quadTo(14.999f, 6.950f, 14.638f, 5.975f)
            quadTo(14.277f, 5.000f, 13.600f, 4.200f)
            quadTo(13.950f, 4.075f, 14.300f, 4.037f)
            quadTo(14.650f, 3.999f, 15.000f, 4.000f)
            quadTo(16.650f, 4.000f, 17.825f, 5.175f)
            quadTo(19.000f, 6.350f, 19.000f, 8.000f)
            quadTo(19.000f, 9.650f, 17.825f, 10.825f)
        }
    }
}
