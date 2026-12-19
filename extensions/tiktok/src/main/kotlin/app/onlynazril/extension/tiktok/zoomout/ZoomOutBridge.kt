package app.onlynazril.extension.tiktok.zoomout

import android.content.Context
import android.content.SharedPreferences
import android.view.View

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.Reflect
import app.onlynazril.extension.tiktok.settings.ZoomOutSettings

import java.lang.reflect.Constructor
import java.util.Collections
import java.util.WeakHashMap

/**
 * Bridges TikTok's video adaptation decisions to the zoom-out switch.
 *
 * The app's adaptation pipeline decides FIT or CROP in one threshold method and turns that plus
 * the container and video sizes into layout dimensions in another. Both methods are matched by
 * shape at patch time; this object only replaces their answer with a full-frame fit while the
 * switch is on. Returning null lets the app's own code run unchanged.
 */
object ZoomOutBridge {
    private const val THRESHOLD_OPERATOR_CLASS =
        "com.ss.android.ugc.aweme.videoadaption.adaptionparams.resultoperator." +
            "ThresholdAdaptionResultOperator"
    private const val ADAPTION_RESULT_CLASS =
        "com.ss.android.ugc.aweme.videoadaption.adaptionparams.VideoAdaptionResult"
    private const val SCALE_FIT = "FIT"
    private const val ALIGN_WIDTH = "WIDTH"
    private const val ALIGN_HEIGHT = "HEIGHT"

    private const val PREFS = "tiktokHandle_prefs"

    private val LOCK = Any()

    @Volatile
    private var thresholdParts: ThresholdParts? = null

    @Volatile
    private var resultConstructor: Constructor<*>? = null

    @Volatile
    private var prefs: SharedPreferences? = null

    /** Base fitted dimensions per applied view, so a scale change can relayout the live feed. */
    private val trackedViews: MutableMap<View, IntArray> =
        Collections.synchronizedMap(WeakHashMap<View, IntArray>())

    private val prefListener = object : SharedPreferences.OnSharedPreferenceChangeListener {
        override fun onSharedPreferenceChanged(
            sharedPreferences: SharedPreferences?,
            key: String?,
        ) {
            if (ZoomOutSettings.ENABLED_KEY.equals(key) ||
                ZoomOutSettings.SCALE_KEY.equals(key) ||
                ZoomOutSettings.POSITION_KEY.equals(key)
            ) {
                applyScaleToTrackedViews()
            }
        }
    }

    /**
     * Forces the threshold operator to FIT with the axis that keeps the video's aspect ratio.
     * The area difference keeps the app's original ratio calculation so logging and downstream
     * checks that read it still see the real mismatch.
     */
    @JvmStatic
    fun fitThreshold(
        widthThreshold: Float,
        heightThreshold: Float,
        containerWidth: Int,
        containerHeight: Int,
        videoWidth: Int,
        videoHeight: Int,
    ): Any? {
        try {
            if (!ZoomOutSettings.isEnabled()) return null
            if (!isValid(containerWidth, containerHeight, videoWidth, videoHeight)) return null

            val containerTimesVideoWidth = containerHeight.toLong() * videoWidth
            val videoHeightTimesContainerWidth = videoHeight.toLong() * containerWidth
            val videoWider = containerTimesVideoWidth > videoHeightTimesContainerWidth
            val areaDiff = if (videoWider) {
                1.0f - videoHeightTimesContainerWidth.toFloat() /
                    containerTimesVideoWidth.toFloat()
            } else {
                1.0f - containerTimesVideoWidth.toFloat() /
                    videoHeightTimesContainerWidth.toFloat()
            }

            val parts = thresholdParts()
            val alignName = if (videoWider) ALIGN_WIDTH else ALIGN_HEIGHT
            val align = enumValue(parts.alignType, alignName)
                ?: throw NoSuchFieldException("${parts.alignType.name} has no $alignName")
            return parts.constructor.newInstance(parts.fit, align, areaDiff)
        } catch (failure: Throwable) {
            Debug.warn("zoom out: threshold operator could not be built", failure)
            return null
        }
    }

    /**
     * Recomputes the final layout dimensions as the largest rectangle with the video's aspect
     * ratio that fits inside the container. The original operator is kept: the layout step only
     * reads the result's width and height outside its special MATCH_PARENT branch, and in that
     * branch it derives the same fitted dimensions from the width.
     */
    @JvmStatic
    fun fitAdaptionResult(
        containerWidth: Int,
        containerHeight: Int,
        videoWidth: Int,
        videoHeight: Int,
        operator: Any?,
    ): Any? {
        try {
            if (!ZoomOutSettings.isEnabled() || operator == null) return null
            if (!isValid(containerWidth, containerHeight, videoWidth, videoHeight)) return null

            val dimensions = scaledSize(
                containSize(containerWidth, containerHeight, videoWidth, videoHeight),
            )
            return resultConstructor().newInstance(
                dimensions[0],
                dimensions[1],
                0.0f,
                0.0f,
                operator,
            )
        } catch (failure: Throwable) {
            Debug.warn("zoom out: adaption result could not be built", failure)
            return null
        }
    }

    private fun isValid(
        containerWidth: Int,
        containerHeight: Int,
        videoWidth: Int,
        videoHeight: Int,
    ): Boolean =
        containerWidth > 0 &&
            containerHeight > 0 &&
            videoWidth > 0 &&
            videoHeight > 0

    private fun containSize(
        containerWidth: Int,
        containerHeight: Int,
        videoWidth: Int,
        videoHeight: Int,
    ): IntArray {
        if (videoWidth.toLong() * containerHeight > containerWidth.toLong() * videoHeight) {
            val height = (containerWidth.toLong() * videoHeight / videoWidth).toInt()
            return intArrayOf(containerWidth, Math.max(1, height))
        }
        val width = (containerHeight.toLong() * videoWidth / videoHeight).toInt()
        return intArrayOf(Math.max(1, width), containerHeight)
    }

    /**
     * Registers the view TikTok is about to apply and returns a replacement result when the
     * current vertical position differs from the result's own translation.
     *
     * The result builder always emits TikTok's zero translation. Vertical placement is applied
     * here, on every apply, so a result cached by TikTok under an older setting cannot pin a video
     * to the wrong anchor. Returning null keeps the result unchanged.
     */
    @JvmStatic
    fun adjustApply(view: View?, result: Any?): Any? {
        if (view == null || result == null) return null
        try {
            val width = (Reflect.property(result, "getWidth", "width") as? Number)?.toInt()
                ?: return null
            val height = (Reflect.property(result, "getHeight", "height") as? Number)?.toInt()
                ?: return null
            if (width <= 0 || height <= 0) return null
            ensurePrefsListener(view.context)
            val enabled = ZoomOutSettings.isEnabled()
            val percent = ZoomOutSettings.scalePercent()
            var baseWidth = width
            var baseHeight = height
            if (enabled && percent < ZoomOutSettings.MAX_SCALE_PERCENT) {
                // Undo the floor division used when this result was scaled.
                baseWidth = ((width.toLong() * 100L + percent - 1L) / percent).toInt()
                baseHeight = ((height.toLong() * 100L + percent - 1L) / percent).toInt()
            }
            val parent = view.parent
            val containerHeight = if (parent is View && parent.height > 0) parent.height else 0
            trackedViews[view] = intArrayOf(baseWidth, baseHeight, containerHeight)
            if (!enabled || ZoomOutSettings.delegatesVerticalPosition()) return null

            val targetY = verticalTranslation(containerHeight, height)
            val currentY = Reflect.property(result, "getTranslateY", "translateY")
            if (currentY is Number && currentY.toFloat() == targetY) return null
            val translateX = (Reflect.property(result, "getTranslateX", "translateX") as? Number)
                ?.toFloat() ?: 0.0f
            val operator = Reflect.property(result, "getResultOperator", "resultOperator")
            return resultConstructor().newInstance(
                width,
                height,
                java.lang.Float.valueOf(translateX),
                java.lang.Float.valueOf(targetY),
                operator,
            )
        } catch (failure: Throwable) {
            Debug.warn("zoom out: could not adjust applied result", failure)
            return null
        }
    }

    @Synchronized
    private fun ensurePrefsListener(context: Context?) {
        if (prefs != null || context == null) return
        val app = context.applicationContext ?: return
        val created = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        created.registerOnSharedPreferenceChangeListener(prefListener)
        prefs = created
    }

    private fun applyScaleToTrackedViews(): Int {
        if (!ZoomOutSettings.isEnabled()) return 0
        val percent = ZoomOutSettings.scalePercent()
        return synchronized(trackedViews) {
            var count = 0
            val iterator = trackedViews.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                val view = entry.key
                val base = entry.value
                val width = Math.max(1, base[0] * percent / 100)
                val height = Math.max(1, base[1] * percent / 100)
                val params = view.layoutParams
                if (params != null && (params.width != width || params.height != height)) {
                    params.width = width
                    params.height = height
                    view.layoutParams = params
                    count++
                }
                val parent = view.parent
                val containerHeight = if (parent is View && parent.height > 0) {
                    parent.height
                } else {
                    base[2]
                }
                view.translationY = verticalTranslation(containerHeight, height)
            }
            count
        }
    }

    private fun verticalTranslation(containerHeight: Int, frameHeight: Int): Float {
        val remaining = containerHeight - frameHeight
        if (remaining <= 0) return 0.0f
        val position = ZoomOutSettings.verticalPosition()
        if (position == ZoomOutSettings.POSITION_TOP) return -remaining / 2.0f
        if (position == ZoomOutSettings.POSITION_BOTTOM) return remaining / 2.0f
        return 0.0f
    }

    private fun scaledSize(dimensions: IntArray): IntArray {
        val percent = ZoomOutSettings.scalePercent()
        if (percent >= ZoomOutSettings.MAX_SCALE_PERCENT) return dimensions
        val width = Math.max(1, dimensions[0] * percent / 100)
        val height = Math.max(1, dimensions[1] * percent / 100)
        return intArrayOf(width, height)
    }

    private fun thresholdParts(): ThresholdParts {
        val cached = thresholdParts
        if (cached != null) return cached
        synchronized(LOCK) {
            val inside = thresholdParts
            if (inside != null) return inside
            val operatorClass = Class.forName(THRESHOLD_OPERATOR_CLASS)
            var constructor: Constructor<*>? = null
            val constructors = operatorClass.declaredConstructors
            var index = 0
            while (index < constructors.size) {
                val candidate = constructors[index]
                val parameters = candidate.parameterTypes
                if (parameters.size == 3 &&
                    parameters[0].isEnum &&
                    parameters[1].isEnum
                ) {
                    constructor = candidate
                    break
                }
                index++
            }
            val found = constructor
                ?: throw NoSuchMethodException(
                    "$THRESHOLD_OPERATOR_CLASS has no enum-based constructor",
                )
            found.isAccessible = true
            val scaleType = found.parameterTypes[0]
            val alignType = found.parameterTypes[1]
            val fit = enumValue(scaleType, SCALE_FIT)
                ?: throw NoSuchFieldException("${scaleType.name} has no $SCALE_FIT")
            val created = ThresholdParts(found, scaleType, alignType, fit)
            thresholdParts = created
            return created
        }
    }

    private fun resultConstructor(): Constructor<*> {
        val cached = resultConstructor
        if (cached != null) return cached
        synchronized(LOCK) {
            val inside = resultConstructor
            if (inside != null) return inside
            val resultClass = Class.forName(ADAPTION_RESULT_CLASS)
            val constructors = resultClass.declaredConstructors
            var index = 0
            while (index < constructors.size) {
                val candidate = constructors[index]
                val parameters = candidate.parameterTypes
                if (parameters.size == 5 &&
                    parameters[0].equals(java.lang.Integer.TYPE) &&
                    parameters[1].equals(java.lang.Integer.TYPE)
                ) {
                    candidate.isAccessible = true
                    resultConstructor = candidate
                    return candidate
                }
                index++
            }
            throw NoSuchMethodException(
                "$ADAPTION_RESULT_CLASS has no (int, int, Float, Float, operator) constructor",
            )
        }
    }

    private fun enumValue(enumType: Class<*>, name: String): Any? {
        val constants = enumType.enumConstants ?: return null
        var index = 0
        while (index < constants.size) {
            val constant = constants[index]
            if (constant is Enum<*> && name.equals(constant.name)) return constant
            index++
        }
        return null
    }

    private class ThresholdParts(
        val constructor: Constructor<*>,
        val scaleType: Class<*>,
        val alignType: Class<*>,
        val fit: Any,
    )
}
