package app.onlynazril.extension.tiktok.streakrenew

import android.content.Context

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.Reflect
import app.onlynazril.extension.tiktok.settings.StreakRenewSettings

import java.lang.reflect.Constructor
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.lang.reflect.Proxy
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

/**
 * Sends the daily streak message headlessly through TikTok's own IM core.
 *
 * Path verified with `apk-parser` on 48.3.3 against `SendMessageVM.Nb3` (the chat UI's own
 * send) and its builder state `LX/0Z8M`:
 *
 * - factory: `LX/0KBY;->LIZ(LX/0KBY;)LX/13Mk;` with the `LX/0KBV.LIZ` singleton returns the
 *   concrete builder (`LX/0Z8N`, state `LX/0Z8M`);
 * - `LIZIZ(convId)` sets `LJFF`, the conversation key the validator (`LX/0Z8M.LJ`) requires;
 * - `LJIIIIZZ(content)` appends the content object itself to `LJI`. `LX/0EKn` is an empty
 *   marker superclass of `BaseContent`, so an empty instance serializes to `{}` with no type
 *   and no body. The content must go in as-is;
 * - `LJIIIZ(ByteString)` / `LJIIL(ByteString)` carry the reply/ext protos, both null for a
 *   plain send. The message body is not one of them;
 * - `LJI()` finalizes; `LIZ()` only enqueues into the host's `MessageQueue`, which waits for
 *   an in-app send event that never arrives headlessly. The direct path is
 *   `LX/0Z8M->LJIIIZ(LX/0E0t;)V`: it builds the same `LX/12MQ` list and calls
 *   `IIMCoreProxyService.LIZJ(scope).LJ().LJII(list, strategy, callback)` (`LX/0Cfz.LJII`),
 *   which is the real core send. The task is valid when `LX/0Z8M->LJ()Z` is true (convId
 *   present and content or template list present);
 * - text content: `TextContent.Companion.obtain(String)`;
 * - sticker content: `GifContent` with `setStickerId`, `setUrl(UrlModel)`, mirroring
 *   `LX/0wES.LIZ(Emoji)`.
 *
 * The send event is a dynamic proxy on `LX/0E0t`: `LIZLLL` reports the core's success and
 * `LJFF` carries the failure, so a day is marked fired only after the host confirms delivery.
 * Conversation ids come straight from settings; no cached `Conversation` object is needed.
 */
object StreakSender {

    /**
     * Sends the daily message to every configured conversation.
     *
     * Returns how many sends the host callback confirmed. Callers must only mark the day fired
     * when this is positive; a zero here means nothing reached TikTok, and the next attempt
     * retries instead of skipping the day.
     */
    @JvmStatic
    fun sendDaily(context: Context?): Int {
        val app = context?.applicationContext ?: return 0
        return try {
            val targets = StreakRenewSettings.conversations(app)
            if (targets.isEmpty()) {
                Debug.warn("streak renew: no target conversations configured, nothing sent")
                return 0
            }
            val text = StreakRenewSettings.messageText(app)
            val mode = StreakRenewSettings.sendMode(app)
            val wantText = mode == StreakRenewSettings.MODE_TEXT ||
                mode == StreakRenewSettings.MODE_BOTH
            val wantSticker = mode == StreakRenewSettings.MODE_STICKER ||
                mode == StreakRenewSettings.MODE_BOTH
            if (wantText && text.isBlank()) {
                Debug.warn("streak renew: text mode with empty message text, nothing sent")
                return 0
            }
            val sticker = when {
                !wantSticker -> null
                StreakRenewSettings.stickerId(app).isNotBlank() ->
                    pickedSticker(StreakRenewSettings.stickerId(app))
                else -> StreakPickerData.favoriteStickers().firstOrNull()
            }
            if (wantSticker && sticker == null) {
                Debug.warn("streak renew: no favorite sticker picked or cached, nothing sent")
                return 0
            }
            var sent = 0
            var failed = 0
            for (convId in targets) {
                // Sticker goes first, then text; one failure never skips the other send.
                if (wantSticker && sticker != null) {
                    if (sendSticker(convId, sticker, app)) {
                        sent++
                    } else {
                        failed++
                        Debug.warn("streak renew: sticker send failed for $convId")
                    }
                }
                if (wantText) {
                    if (sendText(convId, text)) {
                        sent++
                    } else {
                        failed++
                        Debug.warn("streak renew: text send failed for $convId")
                    }
                }
            }
            if (failed > 0) {
                Debug.warn(
                    "streak renew: confirmed $sent message(s), failed $failed for " +
                        "${targets.size} conversation(s)",
                )
            } else {
                Debug.info(
                    "streak renew: confirmed $sent message(s) for ${targets.size} conversation(s)",
                )
            }
            sent
        } catch (failure: Throwable) {
            Debug.warn("streak renew: send failed", failure)
            0
        }
    }

    /** Sends one text message to [convId] through the core builder. Returns success. */
    private fun sendText(convId: String, text: String): Boolean {
        return try {
            val content = textContentOf(text) ?: return false
            sendViaBuilder(convId, content)
        } catch (failure: Throwable) {
            Debug.warn("streak renew: text send failed", failure)
            false
        }
    }

    /** Sends one favorite sticker to [convId]. Returns success. */
    private fun sendSticker(
        convId: String,
        sticker: StreakPickerData.FavoriteSticker,
        context: Context,
    ): Boolean {
        return try {
            if (isGiphySticker(sticker.stickerType)) {
                val content = stickerContentOf(sticker) ?: return false
                sendViaBuilder(convId, content)
            } else {
                val template = stickerTemplateOf(sticker, context) ?: return false
                sendTemplateViaBuilder(convId, template, sticker.stickerType)
            }
        } catch (failure: Throwable) {
            Debug.warn("streak renew: sticker send failed", failure)
            false
        }
    }

    private fun isGiphySticker(type: Int): Boolean =
        type == GIPHY_STICKER || type == THIRD_PARTY_GIPHY || type == THIRD_PARTY_TENOR

    private const val GIPHY_STICKER = 6
    private const val THIRD_PARTY_GIPHY = 7
    private const val THIRD_PARTY_TENOR = 8

    private const val IM_CORE_PROXY_SERVICE =
        "com.bytedance.ies.im.core.api.proxy.IIMCoreProxyService"
    private const val SCOPE_FIELD = "TIKTOK_SOCIAL_IM"
    private const val STATE_CONVERSATION_FIELD = "LJFF"
    private const val STATE_CONTENT_LIST_FIELD = "LJI"
    private const val STATE_TEMPLATE_LIST_FIELD = "LJII"
    private const val STATE_SCENE_FIELD = "LJIIL"

    private const val STICKER_API = "com.ss.android.ugc.aweme.im.sticker.api.IMStickerApi"
    private const val STICKER_ITEM = "com.ss.android.ugc.aweme.im.common.model.StickerItem"
    private const val STICKER_TEMPLATE =
        "com.ss.android.ugc.aweme.im.message.template.card.StickerTemplate"
    private const val PLUGGABLE_EXTENSIONS =
        "com.ss.android.ugc.aweme.framework.services.PluggableExtentionKt"

    /**
     * Runs the host builder setup for one already-built content object, then submits it
     * through the direct core send.
     *
     * Builder setup is `LIZ(LX/0KBV.LIZ)` -> `LIZIZ(convId)` -> `LJIIIIZZ(content)`. The same
     * setters are what the UI's builder branch uses before executing. We deliberately skip
     * `LIZ()` because with the old `im_send_msg_refactor=false` flag it only queues the task
     * in `MessageQueue` and returns; a headless process never receives the queue's completion
     * event. Calling `LJIIIZ(event)` on the state sends directly through `LX/0Cfz.LJII`.
     */
    private fun sendViaBuilder(convId: String, content: Any): Boolean {
        val state = newMessageState(convId) ?: return false
        if (!addStateItem(state, STATE_CONTENT_LIST_FIELD, content)) return false
        return submitDirect(state, content.javaClass.simpleName)
    }

    /** Same builder state, with a `StickerTemplate` added to its template list. */
    private fun sendTemplateViaBuilder(convId: String, template: Any, stickerType: Int): Boolean {
        val state = newMessageState(convId) ?: return false
        // Host send path also tags the state's scene string; the server validates sticker
        // messages against it (text content does not need it).
        if (!setStateString(state, STATE_SCENE_FIELD, stickerScene(stickerType))) return false
        if (!addStateItem(state, STATE_TEMPLATE_LIST_FIELD, template)) return false
        return submitDirect(state, template.javaClass.simpleName)
    }

    /** Scene string host's `LX/13Mx.LJIL(Integer)` attaches to sticker templates. */
    private fun stickerScene(stickerType: Int): String = when (stickerType) {
        AIMOJI_STICKER_STATIC -> "avatar_sticker"
        VIDEO_STICKER_STATIC, VIDEO_STICKER_ANIMATED -> "video_sticker"
        else -> "sticker"
    }

    private const val VIDEO_STICKER_STATIC = 3
    private const val VIDEO_STICKER_ANIMATED = 4
    private const val AIMOJI_STICKER_STATIC = 5

    /** Builds the message state with the conversation already set, or null on any host hop fail. */
    private fun newMessageState(convId: String): Any? {
        if (!coreReady()) {
            Debug.warn("streak renew: IM core send is not ready yet")
            return null
        }
        if (convId.isBlank()) {
            Debug.warn("streak renew: blank conversation id")
            return null
        }
        val context = proxyContext() ?: return null
        val plan = statePlan(context) ?: run {
            Debug.warn("streak renew: message state plan missing")
            return null
        }
        val state = try {
            plan.constructor.newInstance(nextStateId(plan.stateClass), *plan.deps.toTypedArray())
        } catch (failure: Throwable) {
            Debug.warn("streak renew: cannot create message state", failure)
            return null
        }
        if (!setStateString(state, STATE_CONVERSATION_FIELD, convId)) return null
        return state
    }

    private fun setStateString(state: Any, fieldName: String, value: String): Boolean {
        return try {
            val field = Reflect.field(state.javaClass, fieldName) ?: return false
            field.set(state, value)
            true
        } catch (failure: Throwable) {
            Debug.warn("streak renew: cannot set state field $fieldName", failure)
            false
        }
    }

    private fun addStateItem(state: Any, fieldName: String, item: Any): Boolean {
        val list = try {
            Reflect.field(state.javaClass, fieldName)?.get(state) as? MutableList<*>
        } catch (failure: Throwable) {
            Debug.warn("streak renew: cannot read state list $fieldName", failure)
            null
        } ?: run {
            Debug.warn("streak renew: state list $fieldName missing")
            return false
        }
        @Suppress("UNCHECKED_CAST")
        return (list as MutableList<Any?>).add(item)
    }

    private fun nextStateId(stateClass: Class<*>): Int {
        val counter = stateClass.declaredFields.firstOrNull { field ->
            Modifier.isStatic(field.modifiers) && AtomicInteger::class.java.isAssignableFrom(field.type)
        }?.let { field ->
            try {
                Reflect.accessible(field).get(null) as? AtomicInteger
            } catch (_: Throwable) {
                null
            }
        }
        return counter?.incrementAndGet() ?: 1
    }

    /** Submits a populated builder state and waits for the core's send callback. */
    private fun submitDirect(state: Any, kind: String): Boolean {
        val valid = Reflect.declaredMethod(state.javaClass, "LJ")?.invoke(state) as? Boolean
        if (valid != true) {
            Debug.warn("streak renew: builder state rejected before send (valid=$valid)")
            return false
        }
        val direct = directSendMethod(state)
        if (direct == null) {
            Debug.warn("streak renew: direct send method missing on ${state.javaClass.name}")
            return false
        }
        val callback = sendCallback(direct.first.parameterTypes[0]) ?: return false
        direct.first.invoke(state, callback.event)
        if (!callback.await(SEND_CALLBACK_TIMEOUT_MS)) {
            Debug.warn("streak renew: send callback timed out for $kind")
            return false
        }
        if (callback.succeeded.get()) {
            Debug.info("streak renew: send confirmed for $kind")
            return true
        }
        Debug.warn("streak renew: send rejected for $kind (failure=${callback.failure.get()})")
        return false
    }

    private class ProxyContext(
        val apiClass: Class<*>,
        val proxy: Any,
        val scope: Any,
    )

    private class StatePlan(
        val stateClass: Class<*>,
        val constructor: Constructor<*>,
        val deps: List<Any>,
    )

    /** True when TikTok's IM core proxy and message state can be resolved in this process. */
    @JvmStatic
    fun coreReady(): Boolean {
        return try {
            val context = proxyContext() ?: return false
            statePlan(context) != null
        } catch (_: Throwable) {
            false
        }
    }

    private fun proxyContext(): ProxyContext? {
        val apiClass = Reflect.findClass(IM_CORE_PROXY_SERVICE) ?: return null
        val host = apiClass.declaredFields.firstOrNull { field ->
            Modifier.isStatic(field.modifiers) && field.type != apiClass
        }?.let { field ->
            try {
                Reflect.accessible(field).get(null)
            } catch (_: Throwable) {
                null
            }
        } ?: return null
        val serviceMethod = host.javaClass.methods.firstOrNull { method ->
            method.parameterCount == 0 && apiClass.isAssignableFrom(method.returnType)
        } ?: return null
        val proxy = try {
            Reflect.accessible(serviceMethod).invoke(host)
        } catch (_: Throwable) {
            null
        } ?: return null
        val scope = scopeOf(apiClass) ?: return null
        return ProxyContext(apiClass, proxy, scope)
    }

    private fun scopeOf(apiClass: Class<*>): Any? {
        val scopeClass = apiClass.declaredMethods.asSequence()
            .flatMap { method -> method.parameterTypes.asSequence() }
            .firstOrNull { type ->
                Reflect.field(type, SCOPE_FIELD) != null ||
                    type.enumConstants?.any { constant ->
                        (constant as? Enum<*>)?.name == SCOPE_FIELD
                    } == true
            } ?: return null
        return Reflect.field(scopeClass, SCOPE_FIELD)?.get(null)
            ?: scopeClass.enumConstants?.firstOrNull { constant ->
                (constant as? Enum<*>)?.name == SCOPE_FIELD
            }
    }

    /**
     * Resolves the message-state class from the config object the IM core returns for the scope.
     * Its constructor takes the scope id and three of the config's own services; the builder
     * interface and its method names move between builds, so only those shapes are matched.
     */
    private fun statePlan(context: ProxyContext): StatePlan? {
        val scopeClass = context.scope.javaClass
        val scopeMethods = context.apiClass.declaredMethods.filter { method ->
            method.parameterCount == 1 &&
                method.parameterTypes[0].isAssignableFrom(scopeClass) &&
                method.returnType != Void.TYPE
        }
        for (method in scopeMethods) {
            val config = try {
                Reflect.accessible(method).invoke(context.proxy, context.scope)
            } catch (_: Throwable) {
                null
            } ?: continue
            val configValues = config.javaClass.declaredFields.mapNotNull { field ->
                try {
                    Reflect.accessible(field).get(config)
                } catch (_: Throwable) {
                    null
                }
            }
            for (value in configValues) {
                if (value is String || value is Number || value is Boolean) continue
                for (candidate in value.javaClass.methods) {
                    if (candidate.parameterCount != 1 || candidate.returnType != Void.TYPE) continue
                    val stateClass = candidate.parameterTypes[0]
                    if (stateClass.isPrimitive || stateClass.isInterface) continue
                    if (!hasDirectSend(stateClass)) continue
                    val constructor = stateClass.declaredConstructors.firstOrNull { ctor ->
                        ctor.parameterCount == 4 &&
                            ctor.parameterTypes[0] == Integer.TYPE &&
                            ctor.parameterTypes.drop(1).all { type ->
                                configValues.any { type.isInstance(it) }
                            }
                    } ?: continue
                    val deps = constructor.parameterTypes.drop(1).map { type ->
                        configValues.first { type.isInstance(it) }
                    }
                    return StatePlan(
                        stateClass,
                        Reflect.accessible(constructor),
                        deps,
                    )
                }
            }
        }
        return null
    }

    private fun hasDirectSend(stateClass: Class<*>): Boolean {
        return stateClass.methods.any { method ->
            method.parameterCount == 1 &&
                method.returnType == Void.TYPE &&
                method.parameterTypes[0].isInterface
        }
    }

    /** The state's single-argument send method and its callback interface. */
    private fun directSendMethod(state: Any): Pair<Method, Class<*>>? {
        val stateClass = state.javaClass
        val method = stateClass.declaredMethods.firstOrNull { candidate ->
            candidate.parameterCount == 1 &&
                candidate.returnType == Void.TYPE &&
                candidate.parameterTypes[0].isInterface
        }?.let { Reflect.accessible(it) } ?: return null
        val eventType = method.parameterTypes.firstOrNull() ?: return null
        return Pair(method, eventType)
    }

    /** Dynamic event proxy that completes on the core's success or failure callback. */
    private fun sendCallback(eventClass: Class<*>): SendCallback? {
        return try {
            SendCallback.create(eventClass)
        } catch (failure: Throwable) {
            Debug.warn("streak renew: cannot create send callback", failure)
            null
        }
    }

    private class SendCallback private constructor(
        val event: Any,
        private val latch: CountDownLatch,
    ) {
        val succeeded = AtomicBoolean(false)
        val failure = AtomicReference<Any?>(null)

        fun await(timeoutMillis: Long): Boolean = latch.await(timeoutMillis, TimeUnit.MILLISECONDS)

        private fun complete(ok: Boolean, error: Any?) {
            succeeded.set(ok)
            failure.set(error)
            latch.countDown()
        }

        private val handler = object : InvocationHandler {
            override fun invoke(proxy: Any, method: Method, args: Array<out Any?>?): Any? {
                if (method.declaringClass == Any::class.java) {
                    return when (method.name) {
                        "toString" -> "StreakSendCallback"
                        "hashCode" -> System.identityHashCode(proxy)
                        "equals" -> proxy === args?.firstOrNull()
                        else -> null
                    }
                }
                when (method.name) {
                    "LIZLLL" -> complete(true, null)
                    "LJFF" -> complete(false, args?.lastOrNull())
                }
                return null
            }
        }

        companion object {
            fun create(eventClass: Class<*>): SendCallback {
                val latch = CountDownLatch(1)
                val holder = arrayOfNulls<SendCallback>(1)
                val event = Proxy.newProxyInstance(
                    eventClass.classLoader,
                    arrayOf(eventClass),
                    InvocationHandler { proxy, method, args ->
                        holder[0]?.handler?.invoke(proxy, method, args)
                    },
                )
                val callback = SendCallback(event, latch)
                holder[0] = callback
                return callback
            }
        }
    }

    private fun textContentOf(text: String): Any? {
        val companionClass = Reflect.findClass(
            "com.ss.android.ugc.aweme.im.message.content.TextContent\$Companion",
        ) ?: return null
        val companionField = Reflect.field(
            Reflect.findClass(
                "com.ss.android.ugc.aweme.im.message.content.TextContent",
            ) ?: return null,
            "Companion",
        ) ?: return null
        val companion = companionField.get(null) ?: return null
        val obtain = Reflect.declaredMethod(companionClass, "obtain", String::class.java)
            ?: return null
        return obtain.invoke(companion, text)
    }

    /**
     * A `StickerTemplate` for one favorite sticker.
     *
     * Favorite rows carry sticker types outside GIPHY (for example PHOTO_COMMENT_STICKER), which
     * TikTok's UI sends as a `StickerTemplate` through `IMStickerApi.getImStickerMessageService`.
     * The DB row has the same fields as a host `StickerItem` (`id`, `sticker_type`, image uri and
     * size, set id, creator), so building that model and calling the same service mirrors the
     * in-app sticker panel instead of guessing a `GifContent` payload.
     */
    private fun stickerTemplateOf(
        sticker: StreakPickerData.FavoriteSticker,
        context: Context,
    ): Any? {
        val item = stickerItemOf(sticker) ?: return null
        val api = stickerApi() ?: return null
        val service = Reflect.method(api.javaClass, "getImStickerMessageService")?.invoke(api)
            ?: run {
                Debug.warn("streak renew: sticker message service missing")
                return null
            }
        val build = stickerTemplateBuilder(service) ?: run {
            Debug.warn("streak renew: sticker template builder missing")
            return null
        }
        val template = build.invoke(
            service,
            *arrayOf<Any?>(item, context, null, "", null),
        )
        if (template == null) {
            Debug.warn("streak renew: sticker template returned null for ${sticker.stickerId}")
        }
        return template
    }

    /** The real-named IM sticker API, resolved through the app's own SPI helper. */
    private fun stickerApi(): Any? {
        val apiClass = Reflect.findClass(STICKER_API) ?: run {
            Debug.warn("streak renew: IMStickerApi class missing")
            return null
        }
        val extensions = Reflect.findClass(PLUGGABLE_EXTENSIONS) ?: run {
            Debug.warn("streak renew: PluggableExtentionKt missing")
            return null
        }
        val forReal = Reflect.declaredMethod(
            extensions,
            "pluggableSpiForReal",
            Class::class.java,
        )
        if (forReal != null) {
            try {
                val api = forReal.invoke(null, apiClass)
                if (api != null) return api
            } catch (failure: Throwable) {
                Debug.warn("streak renew: IMStickerApi lookup failed", failure)
            }
        }
        val fallback = Reflect.declaredMethod(
            extensions,
            "pluggableSpi",
            Class::class.java,
        )
        if (fallback != null) {
            try {
                return fallback.invoke(null, apiClass)
            } catch (failure: Throwable) {
                Debug.warn("streak renew: IMStickerApi fallback lookup failed", failure)
            }
        }
        Debug.warn("streak renew: IMStickerApi service missing")
        return null
    }

    /**
     * The five-parameter `StickerItem -> StickerTemplate` builder. Its method name moves between
     * builds, while the real-named parameter and return types stay put.
     */
    private fun stickerTemplateBuilder(service: Any): Method? {
        return service.javaClass.methods.firstOrNull { method ->
            method.parameterCount == 5 &&
                method.parameterTypes[0].name == STICKER_ITEM &&
                method.parameterTypes[1].name == "android.content.Context" &&
                method.returnType.name == STICKER_TEMPLATE
        }?.let { Reflect.accessible(it) }
    }

    /** Minimal `StickerItem` mirroring one `favourite_sticker` row. */
    private fun stickerItemOf(sticker: StreakPickerData.FavoriteSticker): Any? {
        val imageClass = Reflect.findClass("com.ss.android.ugc.aweme.im.common.model.StickerImage")
            ?: return null
        val baseClass = Reflect.findClass("com.ss.android.ugc.aweme.im.common.model.StickerBase")
            ?: return null
        val userClass = Reflect.findClass("com.ss.android.ugc.aweme.im.common.model.StickerUserInfo")
            ?: return null
        val itemClass = Reflect.findClass("com.ss.android.ugc.aweme.im.common.model.StickerItem")
            ?: return null
        val image = newHostInstance(imageClass) ?: return null
        if (!setHostField(image, "uri", sticker.uri)) return null
        val urls = ArrayList<String>()
        if (!sticker.imageUrl.isNullOrBlank()) urls.add(sticker.imageUrl)
        if (!setHostField(image, "urlList", urls)) return null
        if (sticker.width > 0 && !setHostField(image, "width", sticker.width)) return null
        if (sticker.height > 0 && !setHostField(image, "height", sticker.height)) return null

        val base = newHostInstance(baseClass) ?: return null
        val stickerId = sticker.stickerId.toLongOrNull() ?: 0L
        if (!setHostField(base, "id", stickerId)) return null
        if (!setHostField(base, "image", image)) return null
        if (!setHostField(base, "stickerType", sticker.stickerType)) return null

        val user = newHostInstance(userClass) ?: return null
        if (!setHostField(user, "creatorUid", sticker.creatorUid)) return null
        if (!setHostField(user, "creatorNickname", sticker.creatorNickname)) return null

        val item = newHostInstance(itemClass) ?: return null
        if (!setHostField(item, "stickerBase", base)) return null
        if (!setHostField(item, "userInfo", user)) return null
        if (!setHostField(item, "setId", sticker.setId)) return null
        if (sticker.originVideoId > 0L || sticker.originVideoUserId > 0L) {
            val videoClass = Reflect.findClass(
                "com.ss.android.ugc.aweme.im.common.model.VideoToStickerItem",
            ) ?: run {
                Debug.warn("streak renew: VideoToStickerItem class missing")
                return null
            }
            val video = newHostInstance(videoClass) ?: return null
            if (!setHostField(video, "userId", sticker.originVideoUserId)) return null
            if (!setHostField(video, "originalVideoId", sticker.originVideoId)) return null
            if (!setHostField(item, "videoStickerInfo", video)) return null
        }
        return item
    }

    private fun newHostInstance(type: Class<*>): Any? {
        return try {
            Reflect.accessible(type.getDeclaredConstructor()).newInstance()
        } catch (failure: Throwable) {
            Debug.warn("streak renew: cannot construct ${type.name}", failure)
            null
        }
    }

    private fun setHostField(target: Any, name: String, value: Any?): Boolean {
        val field = Reflect.field(target.javaClass, name) ?: run {
            Debug.warn("streak renew: field $name missing on ${target.javaClass.name}")
            return false
        }
        return try {
            field.set(target, value)
            true
        } catch (failure: Throwable) {
            Debug.warn("streak renew: cannot set $name on ${target.javaClass.name}", failure)
            false
        }
    }

    /**
     * A `GifContent` for one GIPHY favorite sticker.
     *
     * Mirrors `LX/0wES.LIZ(Emoji)`: the sticker id plus a `UrlModel` carrying the sticker's
     * url list (`urls` in `LX/12MQ` reads the url model back through `getUrl`). The favorite
     * row's url comes from `db_im_sticker`, so no second lookup is needed.
     */
    private fun stickerContentOf(sticker: StreakPickerData.FavoriteSticker): Any? {
        val gifClass = Reflect.findClass(
            "com.ss.android.ugc.aweme.im.message.content.GifContent",
        ) ?: return null
        val content = try {
            Reflect.accessible(gifClass.getDeclaredConstructor()).newInstance()
        } catch (_: Throwable) {
            return null
        }
        if (!invokeSetter(content, "setStickerId", String::class.java, sticker.stickerId)) {
            return null
        }
        if (!sticker.imageUrl.isNullOrBlank()) {
            val urlModel = urlModelOf(sticker.imageUrl) ?: return null
            if (!invokeSetter(content, "setUrl", urlModel.javaClass, urlModel)) return null
        }
        return content
    }

    /** One-argument setter resolved by name and parameter type. */
    private fun invokeSetter(
        target: Any,
        name: String,
        parameterType: Class<*>,
        argument: Any,
    ): Boolean {
        val setter = Reflect.declaredMethod(target.javaClass, name, parameterType)
            ?: Reflect.method(target.javaClass, name)
        if (setter == null) {
            Debug.warn("streak renew: setter $name missing on ${target.javaClass.name}")
            return false
        }
        setter.invoke(target, argument)
        return true
    }

    /** The picked favorite row by sticker id, so its url rides along with the id. */
    private fun pickedSticker(stickerId: String): StreakPickerData.FavoriteSticker? {
        val picked = StreakPickerData.favoriteStickers().firstOrNull { it.stickerId == stickerId }
        if (picked != null) return picked
        // The id was picked before the favorites cache existed or the row left the table:
        // still sendable, just without a url model.
        return StreakPickerData.FavoriteSticker(stickerId, stickerId, null)
    }

    /** A host `UrlModel` carrying one url, or null when the sticker has none. */
    private fun urlModelOf(url: String?): Any? {
        if (url.isNullOrBlank()) return null
        val urlModelClass = Reflect.findClass(
            "com.ss.android.ugc.aweme.base.model.UrlModel",
        ) ?: return null
        val urlModel = try {
            Reflect.accessible(urlModelClass.getDeclaredConstructor()).newInstance()
        } catch (_: Throwable) {
            return null
        }
        val urls = ArrayList<String>()
        urls.add(url)
        return if (invokeSetter(urlModel, "setUrlList", List::class.java, urls)) urlModel else null
    }

    private const val SEND_CALLBACK_TIMEOUT_MS = 30_000L
}
