package app.onlynazril.extension.tiktok.zoomout

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Resources
import android.graphics.Insets
import android.os.Build
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.ImageView

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.Reflect
import app.onlynazril.extension.tiktok.settings.HandleSettings
import app.onlynazril.extension.tiktok.settings.ZoomOutSettings

import java.lang.reflect.Constructor
import java.lang.reflect.Method
import java.util.Collections
import java.util.WeakHashMap

/**
 * Bridges TikTok's video and photo layout decisions to the zoom-out controls.
 *
 * The video adaptation pipeline decides FIT or CROP in one threshold method and turns that plus
 * the container and video sizes into layout dimensions in another. Photo mode reports its image
 * dimensions through its real-named holder, and the bridge fits and transforms the image frame.
 * Both paths are matched structurally at patch time; returning null lets the app's own code run
 * unchanged.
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

    @Volatile
    private var actualScaleResolved = false

    @Volatile
    private var actualScaleMethod: Method? = null

    @Volatile
    private var actualFitType: Any? = null

    /** Base fitted dimensions per applied view, so a scale change can relayout the live feed. */
    private val trackedViews: MutableMap<View, IntArray> =
        Collections.synchronizedMap(WeakHashMap<View, IntArray>())

    /** Source image dimensions per photo view, so live preference changes can re-fit it. */
    private val trackedPhotos: MutableMap<View, IntArray> =
        Collections.synchronizedMap(WeakHashMap<View, IntArray>())

    /** Marks the one geometry call that computes the zoom-in transition's destination. */
    private val transitionTarget = ThreadLocal<Any>()
    private val transitionTargetMarker = Any()

    @JvmStatic
    fun beginTransitionTarget() {
        transitionTarget.set(transitionTargetMarker)
    }

    @JvmStatic
    fun endTransitionTarget() {
        transitionTarget.remove()
    }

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
            // Carry the vertical anchor in the result itself. Apply can run during a
            // transition while the parent has stale or zero height, so reading the
            // parent there would overwrite the anchor with zero.
            val translateY = verticalTranslation(containerHeight, dimensions[1])
            return resultConstructor().newInstance(
                dimensions[0],
                dimensions[1],
                0.0f,
                translateY,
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
            val previous = trackedViews[view]
            val containerHeight = if (parent is View && parent.height > 0) {
                parent.height
            } else {
                previous?.get(2) ?: 0
            }
            trackedViews[view] = intArrayOf(baseWidth, baseHeight, containerHeight)
            if (!enabled || ZoomOutSettings.delegatesVerticalPosition()) return null
            if (containerHeight <= 0) return null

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

    /**
     * Scales a result that an adaption handler built without the shared builder hook.
     * Returns the original result when zoom-out is off or the result cannot be rebuilt.
     */
    @JvmStatic
    fun rescaleResult(result: Any?): Any? {
        if (result == null) return null
        try {
            if (!ZoomOutSettings.isEnabled()) return result
            val width = (Reflect.property(result, "getWidth", "width") as? Number)?.toInt()
                ?: return result
            val height = (Reflect.property(result, "getHeight", "height") as? Number)?.toInt()
                ?: return result
            if (width <= 0 || height <= 0) return result
            val scaled = scaledSize(intArrayOf(width, height))
            if (scaled[0] == width && scaled[1] == height) return result
            val translateX = Reflect.property(result, "getTranslateX", "translateX")
            val translateY = Reflect.property(result, "getTranslateY", "translateY")
            val operator = Reflect.property(result, "getResultOperator", "resultOperator")
            return resultConstructor().newInstance(
                scaled[0],
                scaled[1],
                translateX,
                translateY,
                operator,
            )
        } catch (failure: Throwable) {
            Debug.warn("zoom out: could not rescale an adaption result", failure)
            return result
        }
    }

    /**
     * Recomputes the zoom-in transition's destination geometry so its final scale and anchor
     * match the adapted frame. Returns null for the card geometry or when zoom-out is off.
     */
    @JvmStatic
    fun buildTransitionGeometry(
        mode: Int,
        containerWidth: Int,
        containerHeight: Int,
        videoWidth: Int,
        videoHeight: Int,
        geometryClass: Class<*>?,
    ): Any? {
        if (geometryClass == null) return null
        try {
            if (transitionTarget.get() !== transitionTargetMarker) return null
            if (!ZoomOutSettings.isEnabled()) return null
            if (mode != 1) return null
            val percent = ZoomOutSettings.scalePercent()
            if (!isValid(containerWidth, containerHeight, videoWidth, videoHeight)) return null
            if (containerHeight <= videoHeight) return null

            // The transition container still includes the navigation bar, while the detail
            // player area stops above it. Use the player height so the final frame matches.
            val navBarHeight = navigationBarHeight()
            val contentHeight = Math.max(1, containerHeight - navBarHeight)
            val fitScale = Math.min(
                containerWidth.toFloat() / videoWidth.toFloat(),
                contentHeight.toFloat() / videoHeight.toFloat(),
            )
            val scale = fitScale * (percent / 100.0f)
            val scaledWidth = (videoWidth * scale).toInt()
            val scaledHeight = (videoHeight * scale).toInt()
            val translateX = (containerWidth - scaledWidth) / 2.0f
            val position = ZoomOutSettings.verticalPosition()
            val translateY = if (position == ZoomOutSettings.POSITION_TOP) {
                0.0f
            } else if (position == ZoomOutSettings.POSITION_BOTTOM) {
                contentHeight.toFloat() - scaledHeight
            } else {
                (contentHeight - scaledHeight) / 2.0f
            }
            val constructor = geometryConstructor(geometryClass)
            return constructor.newInstance(
                scale,
                scale,
                translateX,
                translateY,
                containerWidth,
                containerHeight,
                videoWidth,
                videoHeight,
            )
        } catch (failure: Throwable) {
            Debug.warn("zoom out: could not rebuild transition geometry", failure)
            return null
        }
    }

    private fun navigationBarHeight(): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val context = HandleSettings.appContext()
                if (context != null) {
                    val windowManager =
                        context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                    if (windowManager != null) {
                        val insets: Insets = windowManager.currentWindowMetrics.windowInsets
                            .getInsets(WindowInsets.Type.navigationBars())
                        if (insets.bottom > 0) return insets.bottom
                    }
                }
            } catch (_: Throwable) {
            }
        }
        try {
            val resources = Resources.getSystem()
            val id = resources.getIdentifier("navigation_bar_height", "dimen", "android")
            if (id > 0) return resources.getDimensionPixelSize(id)
        } catch (_: Throwable) {
        }
        return 0
    }

    private fun geometryConstructor(geometryClass: Class<*>): Constructor<*> {
        val constructors = geometryClass.declaredConstructors
        var index = 0
        while (index < constructors.size) {
            val candidate = constructors[index]
            val parameters = candidate.parameterTypes
            if (parameters.size == 8 &&
                parameters[0].equals(java.lang.Float.TYPE) &&
                parameters[1].equals(java.lang.Float.TYPE) &&
                parameters[2].equals(java.lang.Float.TYPE) &&
                parameters[3].equals(java.lang.Float.TYPE) &&
                parameters[4].equals(java.lang.Integer.TYPE) &&
                parameters[5].equals(java.lang.Integer.TYPE) &&
                parameters[6].equals(java.lang.Integer.TYPE) &&
                parameters[7].equals(java.lang.Integer.TYPE)
            ) {
                candidate.isAccessible = true
                return candidate
            }
            index++
        }
        throw NoSuchMethodException("$geometryClass has no float/int geometry constructor")
    }

    /**
     * Registers a photo-mode image and applies the current zoom-out scale and anchor to the
     * frame that holds it. The frame transform is kept outside TikTok's pinch view so pinch
     * reset still returns to the fitted frame.
     */
    @JvmStatic
    fun onPhotoImage(view: View?, imageWidth: Int, imageHeight: Int) {
        if (view == null) return
        try {
            ensurePrefsListener(view.context)
            if (imageWidth > 0 && imageHeight > 0) {
                trackedPhotos[view] = intArrayOf(imageWidth, imageHeight)
            }
            applyPhoto(view)
            schedulePhotoRefresh(view)
        } catch (failure: Throwable) {
            Debug.warn("zoom out: could not adjust photo image", failure)
        }
    }

    /** Re-applies the fitted scale type and transform after TikTok updates a photo's layout. */
    @JvmStatic
    fun refreshPhotoImage(view: View?) {
        if (view == null) return
        try {
            applyPhoto(view)
        } catch (failure: Throwable) {
            Debug.warn("zoom out: could not refresh photo image", failure)
        }
    }

    private fun schedulePhotoRefresh(view: View) {
        view.post(object : Runnable {
            override fun run() {
                try {
                    applyPhoto(view)
                } catch (failure: Throwable) {
                    Debug.warn("zoom out: could not refresh posted photo image", failure)
                }
            }
        })
    }

    private fun applyPhoto(view: View) {
        val state = trackedPhotos[view] ?: return
        val frame = view.parent
        if (frame !is View) return
        val container = frame.parent
        if (container !is View) return
        if (!ZoomOutSettings.isEnabled()) {
            resetPhotoTransform(frame)
            return
        }
        enforcePhotoFit(view)
        val availableWidth = view.width - view.paddingLeft - view.paddingRight
        val availableHeight = view.height - view.paddingTop - view.paddingBottom
        val containerWidth = container.width
        val containerHeight = container.height
        val imageWidth = state[0]
        val imageHeight = state[1]
        if (availableWidth <= 0 || availableHeight <= 0 ||
            containerWidth <= 0 || containerHeight <= 0 ||
            imageWidth <= 0 || imageHeight <= 0
        ) {
            return
        }
        val baseScale = Math.min(
            availableWidth.toDouble() / imageWidth.toDouble(),
            availableHeight.toDouble() / imageHeight.toDouble(),
        )
        val baseWidth = imageWidth * baseScale
        val baseHeight = imageHeight * baseScale
        if (baseWidth <= 0.0 || baseHeight <= 0.0) return
        val percent = ZoomOutSettings.scalePercent()
        val scale = percent / 100.0f
        if (scale <= 0.0f) return
        val targetHeight = baseHeight * scale

        val centerX = view.left + view.paddingLeft + availableWidth / 2.0f
        val centerY = view.top + view.paddingTop + availableHeight / 2.0f
        frame.pivotX = centerX
        frame.pivotY = centerY
        frame.scaleX = scale
        frame.scaleY = scale

        val rawCenterX = frame.left + centerX
        val rawCenterY = frame.top + centerY
        frame.translationX = containerWidth / 2.0f - rawCenterX
        val position = ZoomOutSettings.verticalPosition()
        val desiredCenterY = if (position == ZoomOutSettings.POSITION_TOP) {
            targetHeight / 2.0f
        } else if (position == ZoomOutSettings.POSITION_BOTTOM) {
            containerHeight.toDouble() - targetHeight / 2.0f
        } else if (position == ZoomOutSettings.POSITION_CENTER) {
            containerHeight / 2.0f
        } else {
            // TikTok default leaves vertical placement to TikTok.
            rawCenterY.toDouble()
        }
        frame.translationY = desiredCenterY.toFloat() - rawCenterY
    }

    private fun resetPhotoTransform(frame: View) {
        frame.scaleX = 1.0f
        frame.scaleY = 1.0f
        frame.translationX = 0.0f
        frame.translationY = 0.0f
    }

    private fun enforcePhotoFit(view: View) {
        if (view is ImageView) {
            view.setScaleType(ImageView.ScaleType.FIT_CENTER)
        }
        try {
            resolveActualImageScale(view)
            val method = actualScaleMethod ?: return
            val fitType = actualFitType ?: return
            method.invoke(view, fitType)
        } catch (_: Throwable) {
        }
    }

    private fun resolveActualImageScale(view: View) {
        if (actualScaleResolved) return
        synchronized(LOCK) {
            if (!actualScaleResolved) {
                var owner: Class<*>? = view.javaClass
                var found = false
                while (owner != null && !found) {
                    val declared = owner.declaredMethods
                    var index = 0
                    while (index < declared.size && !found) {
                        val candidate = declared[index]
                        if ("setActualImageScaleType".equals(candidate.name) &&
                            candidate.parameterTypes.size == 1 &&
                            candidate.parameterTypes[0].isEnum
                        ) {
                            candidate.isAccessible = true
                            val constants = candidate.parameterTypes[0].enumConstants
                            if (constants != null) {
                                var constantIndex = 0
                                while (constantIndex < constants.size && !found) {
                                    val constant = constants[constantIndex]
                                    if (constant is Enum<*> &&
                                        "FIT_CENTER".equals(constant.name)
                                    ) {
                                        actualScaleMethod = candidate
                                        actualFitType = constant
                                        found = true
                                    }
                                    constantIndex++
                                }
                            }
                        }
                        index++
                    }
                    if (!found && !"android.view.View".equals(owner.name)) {
                        owner = owner.superclass
                    } else if (!found) {
                        found = true
                    }
                }
                actualScaleResolved = true
            }
            0
        }
    }

    private fun applyPhotoTransforms(): Int {
        var count = 0
        val iterator = trackedPhotos.keys.iterator()
        while (iterator.hasNext()) {
            val view = iterator.next()
            try {
                applyPhoto(view)
                count++
            } catch (failure: Throwable) {
                Debug.warn("zoom out: could not update photo image", failure)
            }
        }
        return count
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
        val enabled = ZoomOutSettings.isEnabled()
        if (!enabled) {
            synchronized(trackedPhotos) {
                applyPhotoTransforms()
            }
            return 0
        }
        val percent = ZoomOutSettings.scalePercent()
        val count = synchronized(trackedViews) {
            var changed = 0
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
                    changed++
                }
                val parent = view.parent
                val containerHeight = if (parent is View && parent.height > 0) {
                    parent.height
                } else {
                    base[2]
                }
                view.translationY = verticalTranslation(containerHeight, height)
            }
            changed
        }
        synchronized(trackedPhotos) {
            applyPhotoTransforms()
        }
        return count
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
