package app.onlynazril.extension.tiktok.streakrenew

import android.content.Context

import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.Reflect
import app.onlynazril.extension.tiktok.settings.StreakRenewSettings

import java.lang.reflect.InvocationHandler
import java.lang.reflect.Method
import java.lang.reflect.Proxy
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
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
                Debug.warn(
                    "streak renew: no target conversations configured, nothing sent",
                    IllegalStateException("no targets"),
                )
                return 0
            }
            val text = StreakRenewSettings.messageText(app)
            val mode = StreakRenewSettings.sendMode(app)
            val wantText = mode == StreakRenewSettings.MODE_TEXT ||
                mode == StreakRenewSettings.MODE_BOTH
            val wantSticker = mode == StreakRenewSettings.MODE_STICKER ||
                mode == StreakRenewSettings.MODE_BOTH
            if (wantText && text.isBlank()) {
                Debug.warn(
                    "streak renew: text mode with empty message text, nothing sent",
                    IllegalStateException("empty text"),
                )
                return 0
            }
            val sticker = when {
                !wantSticker -> null
                StreakRenewSettings.stickerId(app).isNotBlank() ->
                    pickedSticker(StreakRenewSettings.stickerId(app))
                else -> StreakPickerData.favoriteStickers().firstOrNull()
            }
            if (wantSticker && sticker == null) {
                Debug.warn(
                    "streak renew: no favorite sticker picked or cached, nothing sent",
                    IllegalStateException("no sticker"),
                )
                return 0
            }
            var sent = 0
            for (convId in targets) {
                // A partial day (for example text timed out, sticker succeeded) must not mark
                // the day fired: the retry has to deliver the whole picked set.
                if (wantText) {
                    if (!sendText(convId, text)) {
                        Debug.warn(
                            "streak renew: text send failed, will retry full set",
                            IllegalStateException("text failed"),
                        )
                        return 0
                    }
                    sent++
                }
                if (wantSticker && sticker != null) {
                    if (!sendSticker(convId, sticker, app)) {
                        Debug.warn(
                            "streak renew: sticker send failed, will retry full set",
                            IllegalStateException("sticker failed"),
                        )
                        return 0
                    }
                    sent++
                }
            }
            Debug.warn(
                "streak renew: confirmed $sent message(s) for ${targets.size} conversation(s)",
                IllegalStateException("sent=$sent"),
            )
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
        val prepared = prepareBuilder(convId) ?: return false
        val builder = prepared.first
        val state = prepared.second
        // The content object itself is the `LX/0EKn` entry. Its class is the message type
        // (`LX/0Dyx.LJIJ` reads it back at execute time), so a bare marker instance here
        // produces a typeless `{}` payload that execution skips without any error.
        if (!invokeOne(content, builder, "LJIIIIZZ")) return false
        return submitDirect(state, content.javaClass.simpleName)
    }

    /** Same builder setup, with a `StickerTemplate` added through `LJIILJJIL`. */
    private fun sendTemplateViaBuilder(convId: String, template: Any, stickerType: Int): Boolean {
        val prepared = prepareBuilder(convId) ?: return false
        val builder = prepared.first
        val state = prepared.second
        // Host send path also tags the state's scene string; the server validates sticker
        // messages against it (text content does not need it).
        if (!invokeOne(builder, "LJIILIIL", String::class.java, stickerScene(stickerType))) {
            return false
        }
        val templateClass = Reflect.findClass(
            "com.ss.android.ugc.aweme.im.message.template.card.BaseTemplate",
        )
        val added = if (templateClass != null) {
            invokeOne(builder, "LJIILJJIL", templateClass, template)
        } else {
            invokeBuilderOneArg(builder, "LJIILJJIL", template)
        }
        if (!added) return false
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

    /** Builder and its state with the conversation set, or null when any host hop fails. */
    private fun prepareBuilder(convId: String): Pair<Any, Any>? {
        if (!coreReady()) {
            Debug.warn(
                "streak renew: IM core send is not ready yet",
                IllegalStateException("sink not ready"),
            )
            return null
        }
        if (convId.isBlank()) {
            Debug.warn(
                "streak renew: blank conversation id",
                IllegalStateException("no convId"),
            )
            return null
        }
        val builder = builderOrNull() ?: return null
        if (!invokeOne(builder, "LIZIZ", String::class.java, convId)) return null
        val state = Reflect.field(builder.javaClass, "LIZIZ")?.get(builder) ?: run {
            Debug.warn(
                "streak renew: builder state missing on ${builder.javaClass.name}",
                NoSuchFieldException("LX/0Z8N.LIZIZ"),
            )
            return null
        }
        return Pair(builder, state)
    }

    /** Submits a populated builder state and waits for the core's send callback. */
    private fun submitDirect(state: Any, kind: String): Boolean {
        val valid = Reflect.declaredMethod(state.javaClass, "LJ")?.invoke(state) as? Boolean
        if (valid != true) {
            Debug.warn(
                "streak renew: builder state rejected before send",
                IllegalStateException("valid=$valid"),
            )
            return false
        }
        val direct = directSendMethod(state)
        if (direct == null) {
            Debug.warn(
                "streak renew: direct send method missing on ${state.javaClass.name}",
                NoSuchMethodException("LX/0Z8M.LJIIIZ"),
            )
            return false
        }
        val callback = sendCallback(direct.first.parameterTypes[0]) ?: return false
        direct.first.invoke(state, callback.event)
        if (!callback.await(SEND_CALLBACK_TIMEOUT_MS)) {
            Debug.warn(
                "streak renew: send callback timed out for $kind",
                IllegalStateException("timeout"),
            )
            return false
        }
        if (callback.succeeded.get()) {
            Debug.warn(
                "streak renew: send confirmed for $kind",
                IllegalStateException("confirmed"),
            )
            return true
        }
        Debug.warn(
            "streak renew: send rejected for $kind",
            IllegalStateException("failure=${callback.failure.get()}"),
        )
        return false
    }

    /** True when TikTok's IM core proxy and send sink are available in this process. */
    @JvmStatic
    fun coreReady(): Boolean {
        return try {
            val scope = scopeOf() ?: return false
            val proxyClass = Reflect.findClass("X.0CJz") ?: return false
            val proxy = Reflect.method(proxyClass, "LIZ")?.invoke(null) ?: return false
            val kernelMethod = Reflect.declaredMethod(proxy.javaClass, "LIZJ", scope.javaClass)
                ?: return false
            val kernel = kernelMethod.invoke(proxy, scope) ?: return false
            Reflect.method(kernel.javaClass, "LJ")?.invoke(kernel) != null
        } catch (_: Throwable) {
            false
        }
    }

    private fun scopeOf(): Any? {
        val scopeClass = Reflect.findClass("X.0CGV") ?: return null
        return Reflect.field(scopeClass, "TIKTOK_SOCIAL_IM")?.get(null)
    }

    /**
     * `LX/0Z8M->LJIIIZ(LX/0E0t;)V` and the event interface. The parameter is resolved through
     * the host type, with a one-parameter fallback so an obfuscated interface rename cannot
     * hide the send method.
     */
    private fun directSendMethod(state: Any): Pair<Method, Class<*>>? {
        val stateClass = state.javaClass
        val eventClass = Reflect.findClass("X.0E0t")
        val method = if (eventClass != null) {
            Reflect.declaredMethod(stateClass, "LJIIIZ", eventClass)
        } else {
            stateClass.declaredMethods.firstOrNull { candidate ->
                candidate.name == "LJIIIZ" && candidate.parameterCount == 1
            }?.let { Reflect.accessible(it) }
        } ?: return null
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

    /** The concrete builder from the factory, or null (already logged) when any hop is missing. */
    private fun builderOrNull(): Any? {
        val builderClass = Reflect.findClass("X.0KBY") ?: run {
            Debug.warn("streak renew: builder factory class missing", NoClassDefFoundError("X.0KBY"))
            return null
        }
        val holderClass = Reflect.findClass("X.0KBV") ?: run {
            Debug.warn("streak renew: builder holder class missing", NoClassDefFoundError("X.0KBV"))
            return null
        }
        val factoryArg = Reflect.field(holderClass, "LIZ")?.get(null) ?: run {
            Debug.warn(
                "streak renew: builder holder instance missing",
                NoSuchFieldException("LX/0KBV.LIZ"),
            )
            return null
        }
        val factory = Reflect.declaredMethod(builderClass, "LIZ", builderClass) ?: run {
            Debug.warn("streak renew: builder factory method missing", NoSuchMethodException("LX/0KBY.LIZ"))
            return null
        }
        return factory.invoke(null, factoryArg) ?: run {
            Debug.warn("streak renew: builder factory returned null", IllegalStateException("LX/0KBY.LIZ"))
            null
        }
    }

    /** Invokes the named one-argument method resolved by its exact parameter type. */
    private fun invokeOne(target: Any, name: String, parameterType: Class<*>, argument: Any): Boolean {
        val method = Reflect.declaredMethod(target.javaClass, name, parameterType) ?: run {
            Debug.warn(
                "streak renew: builder method $name missing on ${target.javaClass.name}",
                NoSuchMethodException(name),
            )
            return false
        }
        method.invoke(target, argument)
        return true
    }

    /** Fallback when the host interface type is not loadable: pick the one-arg setter. */
    private fun invokeBuilderOneArg(target: Any, name: String, argument: Any): Boolean {
        val method = target.javaClass.declaredMethods.firstOrNull { candidate ->
            candidate.name == name &&
                candidate.parameterCount == 1 &&
                candidate.parameterTypes[0].isInstance(argument)
        }?.let { Reflect.accessible(it) }
        if (method == null) {
            Debug.warn(
                "streak renew: builder method $name missing on ${target.javaClass.name}",
                NoSuchMethodException(name),
            )
            return false
        }
        method.invoke(target, argument)
        return true
    }

    /**
     * Appends [content] through `LJIIIIZZ`.
     *
     * The declared parameter is the empty marker superclass `LX/0EKn`, which `BaseContent`
     * extends, so the content object is assignable to it directly. No marker instance is
     * created.
     */
    private fun invokeOne(content: Any, builder: Any, name: String): Boolean {
        val contentClass = Reflect.findClass("X.0EKn") ?: run {
            Debug.warn("streak renew: content marker class missing", NoClassDefFoundError("X.0EKn"))
            return false
        }
        if (!contentClass.isInstance(content)) {
            Debug.warn(
                "streak renew: content ${content.javaClass.name} is not a LX/0EKn",
                IllegalStateException("not a content"),
            )
            return false
        }
        return invokeOne(builder, name, contentClass, content)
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
        val hostClass = Reflect.findClass("X.0EA7") ?: run {
            Debug.warn(
                "streak renew: IMStickerApi host missing",
                NoClassDefFoundError("X.0EA7"),
            )
            return null
        }
        val host = Reflect.field(hostClass, "LIZ")?.get(null) ?: run {
            Debug.warn(
                "streak renew: IMStickerApi host instance missing",
                NoSuchFieldException("LX/0EA7.LIZ"),
            )
            return null
        }
        val api = Reflect.method(host.javaClass, "LIZIZ")?.invoke(host) ?: run {
            Debug.warn(
                "streak renew: IMStickerApi service missing",
                IllegalStateException("LX/0EA7.LIZIZ"),
            )
            return null
        }
        val service = Reflect.method(api.javaClass, "getImStickerMessageService")?.invoke(api)
            ?: run {
                Debug.warn(
                    "streak renew: sticker message service missing",
                    IllegalStateException("getImStickerMessageService"),
                )
                return null
            }
        val build = service.javaClass.methods.firstOrNull { method ->
            method.name == "LJIILL" && method.parameterCount == 5
        }?.let { Reflect.accessible(it) } ?: run {
            Debug.warn(
                "streak renew: sticker template builder missing",
                NoSuchMethodException("LX/0KQ1.LJIILL"),
            )
            return null
        }
        val template = build.invoke(
            service,
            *arrayOf<Any?>(item, context, null, "", null),
        )
        if (template == null) {
            Debug.warn(
                "streak renew: sticker template returned null for ${sticker.stickerId}",
                IllegalStateException("template null"),
            )
        }
        return template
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
        setHostField(image, "uri", sticker.uri)
        val urls = ArrayList<String>()
        if (!sticker.imageUrl.isNullOrBlank()) urls.add(sticker.imageUrl)
        setHostField(image, "urlList", urls)
        if (sticker.width > 0) setHostField(image, "width", java.lang.Integer.valueOf(sticker.width))
        if (sticker.height > 0) {
            setHostField(image, "height", java.lang.Integer.valueOf(sticker.height))
        }

        val base = newHostInstance(baseClass) ?: return null
        val stickerId = sticker.stickerId.toLongOrNull() ?: 0L
        setHostField(base, "id", java.lang.Long.valueOf(stickerId))
        setHostField(base, "image", image)
        setHostField(base, "stickerType", java.lang.Integer.valueOf(sticker.stickerType))

        val user = newHostInstance(userClass) ?: return null
        setHostField(user, "creatorUid", java.lang.Long.valueOf(sticker.creatorUid))
        setHostField(user, "creatorNickname", sticker.creatorNickname)

        val item = newHostInstance(itemClass) ?: return null
        setHostField(item, "stickerBase", base)
        setHostField(item, "userInfo", user)
        setHostField(item, "setId", java.lang.Long.valueOf(sticker.setId))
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

    private fun setHostField(target: Any, name: String, value: Any?) {
        val field = Reflect.field(target.javaClass, name) ?: run {
            Debug.warn(
                "streak renew: field $name missing on ${target.javaClass.name}",
                NoSuchFieldException(name),
            )
            return
        }
        try {
            field.set(target, value)
        } catch (failure: Throwable) {
            Debug.warn("streak renew: cannot set $name on ${target.javaClass.name}", failure)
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
        invokeSetter(content, "setStickerId", String::class.java, sticker.stickerId)
        val urlModel = urlModelOf(sticker.imageUrl)
        if (urlModel != null) {
            invokeSetter(content, "setUrl", urlModel.javaClass, urlModel)
        }
        return content
    }

    /** One-argument setter resolved by name and parameter type. Missing setter logs and skips. */
    private fun invokeSetter(target: Any, name: String, parameterType: Class<*>, argument: Any) {
        val setter = Reflect.declaredMethod(target.javaClass, name, parameterType)
            ?: Reflect.method(target.javaClass, name)
        if (setter == null) {
            Debug.warn(
                "streak renew: setter $name missing on ${target.javaClass.name}",
                NoSuchMethodException(name),
            )
            return
        }
        setter.invoke(target, argument)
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
        invokeSetter(urlModel, "setUrlList", List::class.java, urls)
        return urlModel
    }

    private const val SEND_CALLBACK_TIMEOUT_MS = 30_000L
}
