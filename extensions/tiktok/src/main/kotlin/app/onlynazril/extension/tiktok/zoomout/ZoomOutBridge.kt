package app.onlynazril.extension.tiktok.zoomout

import android.view.View
import android.view.ViewGroup

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.Reflect
import app.onlynazril.extension.tiktok.settings.ZoomOutSettings

import java.lang.reflect.Field
import java.util.Collections
import java.util.WeakHashMap

/**
 * Scales a feed player view's container so the whole video frame fits inside it.
 *
 * The patch calls [onPlayerViewCreated] at the feed player view's constructor exit, when the
 * container it was built in and the item's page params both exist. The container is scaled,
 * not the video view inside it: the pinch gesture scales that inner view, so the two scales
 * multiply instead of overwriting each other, and the wrapper choice behind the container
 * (SurfaceView, TextureView or SurfaceControl) does not matter.
 *
 * The factor is the smallest shrink that fits: with container aspect `Ac` and video aspect
 * `Av`, `min(Ac/Av, Av/Ac)`. It is 1 when the aspects match, so a video already shaped for
 * this screen is left alone, and it follows the container's measured size, so rotations,
 * split-screen and foldables recompute instead of trusting a cached screen size.
 */
object ZoomOutBridge {
    private const val BASE_FEED_PAGE_PARAMS =
        "com.ss.android.ugc.aweme.feed.model.BaseFeedPageParams"
    private const val VIDEO_ITEM_PARAMS =
        "com.ss.android.ugc.aweme.feed.model.VideoItemParams"

    /** One container's video size. Updated in place when a recycled container is rebound. */
    private class FitState(var videoWidth: Int, var videoHeight: Int)

    /** A video's own size, from the page params or the aweme's video entry. */
    private class VideoSize(val width: Int, val height: Int)

    private val states: MutableMap<View, FitState> =
        Collections.synchronizedMap(WeakHashMap<View, FitState>())

    @JvmStatic
    fun isEnabled(): Boolean = ZoomOutSettings.isEnabled()

    @JvmStatic
    fun onPlayerViewCreated(player: Any?) {
        if (player == null) return
        try {
            val container = findContainer(player)
            if (container == null) return
            val size = findVideoSize(player)
            if (size == null) {
                reset(container)
                return
            }
            register(container, size.width, size.height)
        } catch (t: Throwable) {
            Debug.warn("zoom out: player view handling failed", t)
        }
    }

    /** The player view's own container: its one direct `ViewGroup` field. */
    private fun findContainer(player: Any): ViewGroup? {
        val fields = Reflect.allFields(player.javaClass)
        var index = 0
        while (index < fields.size) {
            val value = fieldValue(fields[index], player)
            if (value is ViewGroup) return value
            index++
        }
        return null
    }

    /**
     * The item's video size, or null when neither source carries one.
     *
     * First source is the page params the player view was built with, reached through the
     * params object's `BaseFeedPageParams` field. The fallback walks item params to the
     * aweme to its video, for items whose page params carry no size.
     */
    private fun findVideoSize(player: Any): VideoSize? {
        val pageParams = findPageParams(player)
        if (pageParams != null) {
            val fromParams = sizeOf(
                pageParams,
                "getVideoWidth",
                "videoWidth",
                "getVideoHeight",
                "videoHeight",
            )
            if (fromParams != null) return fromParams
        }
        val itemParams = findItemParams(player) ?: return null
        val aweme = Reflect.property(itemParams, "getAweme", "mAweme") ?: return null
        val video = Reflect.property(aweme, "getVideo", "video") ?: return null
        return sizeOf(video, "getWidth", "width", "getHeight", "height")
    }

    private fun findPageParams(player: Any): Any? =
        findNestedTypedField(player, BASE_FEED_PAGE_PARAMS)

    /** The item params inside the player view's params object, for the fallback path. */
    private fun findItemParams(player: Any): Any? =
        findNestedTypedField(player, VIDEO_ITEM_PARAMS)

    /** The first field of any direct field value of [player] whose type matches [typeName]. */
    private fun findNestedTypedField(player: Any, typeName: String): Any? {
        val fields = Reflect.allFields(player.javaClass)
        var index = 0
        while (index < fields.size) {
            val holder = fieldValue(fields[index], player)
            // The container is a View; the params holder never is. Skipping views also
            // keeps the scan out of the whole View field hierarchy.
            if (holder != null && holder !is View) {
                val found = findTypedField(holder, typeName)
                if (found != null) return found
            }
            index++
        }
        return null
    }

    /** The value of the target's first field whose type is or extends the named class. */
    private fun findTypedField(target: Any, typeName: String): Any? {
        val fields = Reflect.allFields(target.javaClass)
        var index = 0
        while (index < fields.size) {
            val field = fields[index]
            if (isTypeOrSubclass(field.type, typeName)) {
                val value = fieldValue(field, target)
                if (value != null) return value
            }
            index++
        }
        return null
    }

    private fun isTypeOrSubclass(type: Class<*>, typeName: String): Boolean {
        var current: Class<*>? = type
        while (current != null) {
            if (current.name == typeName) return true
            current = current.superclass
        }
        return false
    }

    private fun sizeOf(
        target: Any,
        widthGetter: String,
        widthField: String,
        heightGetter: String,
        heightField: String,
    ): VideoSize? {
        val width = Reflect.property(target, widthGetter, widthField) as? Number ?: return null
        val height = Reflect.property(target, heightGetter, heightField) as? Number ?: return null
        if (width.toInt() <= 0 || height.toInt() <= 0) return null
        return VideoSize(width.toInt(), height.toInt())
    }

    private fun fieldValue(field: Field, target: Any): Any? {
        try {
            field.isAccessible = true
            return field.get(target)
        } catch (_: Throwable) {
            return null
        }
    }

    private fun register(container: ViewGroup, videoWidth: Int, videoHeight: Int) {
        val state: FitState
        var isNew = false
        synchronized(states) {
            val existing = states[container]
            if (existing != null) {
                existing.videoWidth = videoWidth
                existing.videoHeight = videoHeight
                state = existing
            } else {
                state = FitState(videoWidth, videoHeight)
                states[container] = state
                isNew = true
            }
        }
        // Only the registration that created the state adds the listener. It reads the
        // current size from [states] on every layout, so a rebound container follows its
        // new item without a second listener.
        if (isNew) {
            container.addOnLayoutChangeListener(
                object : View.OnLayoutChangeListener {
                    override fun onLayoutChange(
                        view: View,
                        left: Int,
                        top: Int,
                        right: Int,
                        bottom: Int,
                        oldLeft: Int,
                        oldTop: Int,
                        oldRight: Int,
                        oldBottom: Int,
                    ) {
                        // Read the live state, never the captured one: a reset container
                        // carries a zeroed size, and resurrecting the captured size would
                        // reapply a fit its item no longer has.
                        val current = synchronized(states) { states[view] }
                        if (current != null) applyFit(view, current)
                    }
                },
            )
        }
        applyFit(container, state)
    }

    private fun reset(container: View) {
        // Zero the size instead of dropping the state: the layout listener stays the only
        // one on the container, and applyFit leaves the scale at 1 while the size is empty.
        synchronized(states) {
            val state = states[container]
            if (state != null) {
                state.videoWidth = 0
                state.videoHeight = 0
            }
        }
        resetScale(container)
    }

    private fun resetScale(view: View) {
        view.scaleX = 1.0f
        view.scaleY = 1.0f
    }

    private fun applyFit(view: View, state: FitState) {
        if (!isEnabled()) {
            if (view.scaleX != 1.0f || view.scaleY != 1.0f) {
                resetScale(view)
            }
            return
        }
        val width = view.width
        val height = view.height
        if (width <= 0 || height <= 0 || state.videoWidth <= 0 || state.videoHeight <= 0) {
            return
        }
        val containerAspect = width.toFloat() / height.toFloat()
        val videoAspect = state.videoWidth.toFloat() / state.videoHeight.toFloat()
        var scale = containerAspect / videoAspect
        val heightScale = videoAspect / containerAspect
        if (heightScale < scale) scale = heightScale
        if (scale > 1.0f) scale = 1.0f
        view.pivotX = width / 2.0f
        view.pivotY = height / 2.0f
        view.scaleX = scale
        view.scaleY = scale
    }
}
