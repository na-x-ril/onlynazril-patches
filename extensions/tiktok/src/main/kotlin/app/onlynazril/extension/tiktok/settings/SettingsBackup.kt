package app.onlynazril.extension.tiktok.settings

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import android.widget.Toast

import app.onlynazril.extension.tiktok.Surfaces
import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.internal.RestartPrompt
import app.onlynazril.extension.tiktok.settings.bytes as fontBytes
import app.onlynazril.extension.tiktok.settings.has as fontHas
import app.onlynazril.extension.tiktok.settings.isEnabled as fontEnabled
import app.onlynazril.extension.tiktok.settings.names as fontNames
import app.onlynazril.extension.tiktok.settings.overrides as flagOverrides
import app.onlynazril.extension.tiktok.settings.replaceOverrides as replaceFlagOverrides
import app.onlynazril.extension.tiktok.settings.restore as fontRestore
import app.onlynazril.extension.tiktok.settings.select as fontSelect
import app.onlynazril.extension.tiktok.settings.setEnabled as setFontEnabled
import app.onlynazril.extension.tiktok.settings.storedSelection as fontStoredSelection
import app.onlynazril.extension.tiktok.streakrenew.BackgroundPowerPrompt
import app.onlynazril.extension.tiktok.streakrenew.StreakRenewBridge

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.charset.StandardCharsets
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Exports every switch to one JSON object and loads it back.
 *
 * The format is flat and versioned. Import only touches keys the file carries, so an older or
 * partial file leaves the rest of the settings alone. The imported fonts ride along as gzipped
 * base64, because no storage location survives an uninstall on every ROM, and a font cannot be
 * rebuilt from its name.
 */
object SettingsBackup {
    @JvmField
    val REQUEST_EXPORT: Int = 0x4F4E55

    @JvmField
    val REQUEST_IMPORT: Int = 0x4F4E56

    private const val VERSION = 1
    /** The whole file: a few kilobytes of switches plus the gzipped fonts. */
    private const val MAX_BYTES = 16 * 1024 * 1024
    /** How much gzipped font data one export carries. */
    private const val MAX_FONTS_BYTES = 12L * 1024 * 1024

    private class BooleanField(
        val key: String,
        val get: (Context) -> Boolean,
        val set: (Context, Boolean) -> Unit,
        val legacyKey: String? = null,
    )

    /** Flat boolean switches share one export/import path. */
    private val BOOLEAN_FIELDS: List<BooleanField> = listOf(
        BooleanField(
            "handle_enabled",
            { HandleSettings.isEnabled(it) },
            { c, v -> HandleSettings.setEnabled(c, v) },
        ),
        BooleanField(
            "region_enabled",
            { HandleSettings.isRegionEnabled(it) },
            { c, v -> HandleSettings.setRegionEnabled(c, v) },
        ),
        BooleanField(
            "region_name",
            { HandleSettings.isRegionName(it) },
            { c, v -> HandleSettings.setRegionName(c, v) },
        ),
        BooleanField(
            "post_time_enabled",
            { HandleSettings.isPostTimeEnabled(it) },
            { c, v -> HandleSettings.setPostTimeEnabled(c, v) },
        ),
        BooleanField(
            "post_time_compact",
            { HandleSettings.isCompactEnabled(it) },
            { c, v -> HandleSettings.setCompactEnabled(c, v) },
        ),
        BooleanField(
            "clock",
            { HandleSettings.isClockEnabled(it) },
            { c, v -> HandleSettings.setClockEnabled(c, v) },
            "comment_clock",
        ),
        BooleanField(
            "feed_filter_ads",
            { FeedFilterSettings.isAdsEnabled(it) },
            { c, v -> FeedFilterSettings.setAdsEnabled(c, v) },
        ),
        BooleanField(
            "feed_filter_survey",
            { FeedFilterSettings.isSurveyEnabled(it) },
            { c, v -> FeedFilterSettings.setSurveyEnabled(c, v) },
        ),
        BooleanField(
            "feed_filter_live",
            { FeedFilterSettings.isLiveEnabled(it) },
            { c, v -> FeedFilterSettings.setLiveEnabled(c, v) },
        ),
        BooleanField(
            "feed_filter_drama",
            { FeedFilterSettings.isDramaEnabled(it) },
            { c, v -> FeedFilterSettings.setDramaEnabled(c, v) },
        ),
        BooleanField(
            "feed_filter_shop",
            { FeedFilterSettings.isShopEnabled(it) },
            { c, v -> FeedFilterSettings.setShopEnabled(c, v) },
        ),
        BooleanField(
            "speed_up_only",
            { SpeedOnlySettings.isEnabled(it) },
            { c, v -> SpeedOnlySettings.setEnabled(c, v) },
        ),
        BooleanField(
            "resume_playback_enabled",
            { ResumePlaybackSettings.isEnabled(it) },
            { c, v -> ResumePlaybackSettings.setEnabled(c, v) },
        ),
        BooleanField(
            "captcha_hide_enabled",
            { CaptchaSettings.isEnabled(it) },
            { c, v -> CaptchaSettings.setEnabled(c, v) },
        ),
        BooleanField(
            "remove_contacts_popup",
            { ContactsSettings.isEnabled(it) },
            { c, v -> ContactsSettings.setEnabled(c, v) },
        ),
        BooleanField(
            "comment_copy_without_username",
            { CommentCopySettings.isEnabled(it) },
            { c, v -> CommentCopySettings.setEnabled(c, v) },
        ),
        BooleanField(
            "comment_translate_enabled",
            { CommentTranslateSettings.isEnabled(it) },
            { c, v -> CommentTranslateSettings.setEnabled(c, v) },
        ),
        BooleanField(
            "always_show_seekbar",
            { AlwaysShowSeekBarSettings.isEnabled(it) },
            { c, v -> AlwaysShowSeekBarSettings.setEnabled(c, v) },
        ),
        BooleanField(
            "zoom_out_video_enabled",
            { ZoomOutSettings.isEnabled(it) },
            { c, v -> ZoomOutSettings.setEnabled(c, v) },
        ),
        BooleanField(
            "download_enabled",
            { DownloadSettings.isEnabled(it) },
            { c, v -> DownloadSettings.setEnabled(c, v) },
        ),
        BooleanField(
            "download_no_watermark",
            { DownloadSettings.isNoWatermarkEnabled(it) },
            { c, v -> DownloadSettings.setNoWatermarkEnabled(c, v) },
        ),
        BooleanField(
            "download_every_sheet",
            { DownloadSettings.isEverySheetEnabled(it) },
            { c, v -> DownloadSettings.setEverySheetEnabled(c, v) },
        ),
        BooleanField(
            "download_best_quality",
            { DownloadSettings.isBestQualityEnabled(it) },
            { c, v -> DownloadSettings.setBestQualityEnabled(c, v) },
        ),
        BooleanField(
            "profile_bg_enabled",
            { ProfileBgSettings.isEnabled(it) },
            { c, v -> ProfileBgSettings.setEnabled(c, v) },
        ),
        BooleanField(
            "keep_screen_enabled",
            { KeepScreenSettings.isEnabled(it) },
            { c, v -> KeepScreenSettings.setEnabled(c, v) },
        ),
        BooleanField(
            "keep_refresh_rate",
            { RefreshRateSettings.isKeepRefreshRateEnabled(it) },
            { c, v -> RefreshRateSettings.setKeepRefreshRateEnabled(c, v) },
        ),
        BooleanField(
            "pause_image_search_disabled",
            { PauseImageSearchSettings.isDisabled(it) },
            { c, v -> PauseImageSearchSettings.setDisabled(c, v) },
        ),
        BooleanField(
            "feed_search_hidden",
            { FeedSearchSettings.isHidden(it) },
            { c, v -> FeedSearchSettings.setHidden(c, v) },
        ),
        BooleanField(
            "profile_avatar_left",
            { FeedSearchSettings.isProfileAvatarLeftEnabled(it) },
            { c, v -> FeedSearchSettings.setProfileAvatarLeftEnabled(c, v) },
        ),
        BooleanField(
            "improve_app_startup_enabled",
            { FeedSearchSettings.isAppStartupEnabled(it) },
            { c, v -> FeedSearchSettings.setAppStartupEnabled(c, v) },
        ),
        BooleanField(
            "lite_mode_startup_enabled",
            { FeedSearchSettings.isLiteModeEnabled(it) },
            { c, v -> FeedSearchSettings.setLiteModeEnabled(c, v) },
        ),
        BooleanField(
            "comment_media_enabled",
            { FeedSearchSettings.isCommentMediaEnabled(it) },
            { c, v -> FeedSearchSettings.setCommentMediaEnabled(c, v) },
        ),
        BooleanField(
            "speed_3x_enabled",
            { FeedSearchSettings.isSpeed3xEnabled(it) },
            { c, v -> FeedSearchSettings.setSpeed3xEnabled(c, v) },
        ),
        BooleanField(
            "creator_hd_enabled",
            { FeedSearchSettings.isCreatorHdEnabled(it) },
            { c, v -> FeedSearchSettings.setCreatorHdEnabled(c, v) },
        ),
        BooleanField(
            "copy_handle_on_hold",
            { HandleSettings.isCopyOnHoldEnabled(it) },
            { c, v -> HandleSettings.setCopyOnHoldEnabled(c, v) },
        ),
    )

    /** Returns whether the result belonged to the backup pickers. */
    @JvmStatic
    fun onActivityResult(
        activity: Activity?,
        requestCode: Int,
        resultCode: Int,
        data: Intent?,
    ): Boolean {
        if (requestCode != REQUEST_EXPORT && requestCode != REQUEST_IMPORT) return false
        if (resultCode != Activity.RESULT_OK || data == null) return true
        if (activity == null) return true
        val uri: Uri = data.data ?: return true

        if (requestCode == REQUEST_EXPORT) {
            val done = write(activity, uri)
            Toast.makeText(
                activity,
                if (done) "Settings exported" else "Export failed",
                Toast.LENGTH_SHORT,
            ).show()
        } else {
            val imported = read(activity, uri)
            val missing: String? = imported.fontMissing
            val message: String
            if (!imported.ok) {
                message = "Import failed"
            } else if (missing != null) {
                message = "Settings imported, but the font $missing is not on this device. Pick it again."
            } else {
                message = "Settings imported"
            }
            Toast.makeText(
                activity,
                message,
                if (imported.fontMissing != null) Toast.LENGTH_LONG else Toast.LENGTH_SHORT,
            ).show()
            if (imported.ok) {
                TikTokActivityHook.refreshScreen()
                if (imported.askBattery) {
                    RestartPrompt.askNow(activity) {
                        BackgroundPowerPrompt.maybePrompt(activity, true)
                    }
                } else {
                    RestartPrompt.askNow(activity)
                }
            }
        }
        return true
    }

    /** What an import did, and whether the streak toggle needs the battery prompt. */
    private class Imported(
        @JvmField val ok: Boolean,
        @JvmField val fontMissing: String?,
        @JvmField val askBattery: Boolean = false,
    )

    private fun write(context: Context, uri: Uri): Boolean {
        try {
            val out = context.getContentResolver().openOutputStream(uri, "wt") ?: return false
            out.use { it.write(utf8Bytes(toJson(context))) }
            return true
        } catch (e: IOException) {
            Debug.print("settings: export failed (" + e + ")" + Debug.by(4))
            return false
        } catch (e: JSONException) {
            Debug.print("settings: export failed (" + e + ")" + Debug.by(4))
            return false
        } catch (e: SecurityException) {
            Debug.print("settings: export failed (" + e + ")" + Debug.by(4))
            return false
        }
    }

    private fun utf8Bytes(value: String): ByteArray =
        value.toByteArray(StandardCharsets.UTF_8)

    private fun read(context: Context, uri: Uri): Imported {
        try {
            val input = context.contentResolver.openInputStream(uri) ?: return Imported(false, null)
            input.use { stream ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(8192)
                var total = 0
                while (true) {
                    val count = stream.read(chunk)
                    if (count == -1) break
                    total += count
                    if (total > MAX_BYTES) {
                        Debug.print("settings: file is larger than " + MAX_BYTES + " bytes")
                        return Imported(false, null)
                    }
                    buffer.write(chunk, 0, count)
                }
                return apply(context, buffer.toString(StandardCharsets.UTF_8.name()))
            }
        } catch (e: IOException) {
            Debug.print("settings: import failed (" + e + ")" + Debug.by(4))
            return Imported(false, null)
        } catch (e: SecurityException) {
            Debug.print("settings: import failed (" + e + ")" + Debug.by(4))
            return Imported(false, null)
        }
    }

    private fun toJson(context: Context): String {
        val root = JSONObject()
        root.put("version", VERSION)

        for (field in BOOLEAN_FIELDS) root.put(field.key, field.get(context))

        root.put("date_format", HandleSettings.dateFormat(context).stored)
        root.put("date_pattern", HandleSettings.customDatePattern(context))
        for (surface in Surfaces.ALL) {
            root.put("surface_" + surface, HandleSettings.isSurfaceEnabled(context, surface))
        }

        val views = FeedFilterSettings.minMaxViews()
        val likes = FeedFilterSettings.minMaxLikes()
        root.put("feed_filter_views_min", views[0])
        root.put("feed_filter_views_max", views[1])
        root.put("feed_filter_likes_min", likes[0])
        root.put("feed_filter_likes_max", likes[1])

        root.put("resume_playback_start_s", ResumePlaybackSettings.startSeconds(context))
        root.put("resume_playback_end_s", ResumePlaybackSettings.endSeconds(context))

        root.put("zoom_out_scale_percent", ZoomOutSettings.scalePercent(context))
        root.put("zoom_out_vertical_position", ZoomOutSettings.verticalPosition(context))
        root.put("custom_font_enabled", fontEnabled(context))
        val font = fontStoredSelection(context)
        if (font != null) root.put("custom_font_selected", font)
        val fonts = fonts(context)
        if (fonts.length() > 0) root.put("fonts", fonts)

        root.put("refresh_rate_fps", RefreshRateSettings.fps(context))
        root.put("search_animation_enabled", FeedSearchSettings.isSearchAnimationEnabled(context))
        root.put("tweaks_hold_tab", HoldTweaksSettings.target(context))

        root.put("streak_renew_enabled", StreakRenewSettings.isEnabled(context))
        root.put("streak_renew_seconds_of_day", StreakRenewSettings.secondsOfDay(context))
        root.put("streak_renew_message_text", StreakRenewSettings.messageText(context))
        root.put(
            "streak_renew_conversations",
            StreakRenewSettings.conversations(context).joinToString("\n"),
        )
        root.put("streak_renew_send_mode", StreakRenewSettings.sendMode(context))
        root.put("streak_renew_sticker_id", StreakRenewSettings.stickerId(context))
        root.put("streak_renew_sticker_label", StreakRenewSettings.stickerLabel(context))
        root.put("streak_renew_retry_attempts", StreakRenewSettings.retryAttempts(context))

        val flags = JSONObject()
        for ((key, value) in flagOverrides()) flags.put(key, value)
        root.put("flag_overrides", flags)
        return root.toString(2)
    }

    private fun apply(context: Context, json: String): Imported {
        var fontMissing: String? = null
        try {
            val root = JSONObject(json)
            if (root.optInt("version", VERSION) > VERSION) return Imported(false, null)

            for (field in BOOLEAN_FIELDS) {
                if (root.has(field.key)) {
                    field.set(context, root.optBoolean(field.key))
                } else if (field.legacyKey != null && root.has(field.legacyKey)) {
                    field.set(context, root.optBoolean(field.legacyKey))
                }
            }

            if (root.has("date_format")) {
                HandleSettings.setDateFormat(
                    context,
                    PostDateFormat.fromStored(root.optInt("date_format")),
                )
            }
            if (root.has("date_pattern")) {
                HandleSettings.setCustomDatePattern(context, root.optString("date_pattern"))
            }
            for (surface in Surfaces.ALL) {
                val key = "surface_" + surface
                if (root.has(key)) {
                    HandleSettings.setSurfaceEnabled(context, surface, root.optBoolean(key))
                }
            }

            applyRange(context, root, "feed_filter_views", true)
            applyRange(context, root, "feed_filter_likes", false)

            if (root.has("resume_playback_start_s")) {
                ResumePlaybackSettings.setStartSeconds(
                    context,
                    root.optLong("resume_playback_start_s"),
                )
            }
            if (root.has("resume_playback_end_s")) {
                ResumePlaybackSettings.setEndSeconds(
                    context,
                    root.optLong("resume_playback_end_s"),
                )
            }

            if (root.has("zoom_out_scale_percent")) {
                ZoomOutSettings.setScalePercent(
                    context,
                    root.optInt("zoom_out_scale_percent", ZoomOutSettings.DEFAULT_SCALE_PERCENT),
                )
            }
            if (root.has("zoom_out_vertical_position")) {
                ZoomOutSettings.setVerticalPosition(
                    context,
                    root.optInt(
                        "zoom_out_vertical_position",
                        ZoomOutSettings.DEFAULT_POSITION,
                    ),
                )
            }
            restoreFonts(context, root)
            if (root.has("custom_font_enabled")) {
                setFontEnabled(context, root.optBoolean("custom_font_enabled"))
            }
            if (root.has("custom_font_selected")) {
                // The bytes came with the backup, so the file is here unless the entry was
                // dropped by the size budget. A name with no file left is said out loud.
                val font: String? = optStringOrNull(root, "custom_font_selected")
                if (font != null) {
                    if (fontHas(context, font)) {
                        fontSelect(context, font)
                    } else {
                        fontMissing = font
                    }
                }
            }

            if (root.has("refresh_rate_fps")) {
                RefreshRateSettings.setFps(context, root.optInt("refresh_rate_fps"))
            }
            if (root.has("search_animation_enabled")) {
                FeedSearchSettings.setSearchAnimationEnabled(
                    context,
                    root.optBoolean("search_animation_enabled"),
                )
            } else if (root.has("seamless_search_enabled") || root.has("quick_video_opening_enabled")) {
                // Legacy split switches: combined stays on only if both were on.
                val seamless = !root.has("seamless_search_enabled") ||
                    root.optBoolean("seamless_search_enabled")
                val quickOpen = !root.has("quick_video_opening_enabled") ||
                    root.optBoolean("quick_video_opening_enabled")
                FeedSearchSettings.setSearchAnimationEnabled(context, seamless && quickOpen)
            }
            if (root.has("tweaks_hold_tab")) {
                HoldTweaksSettings.setTarget(context, root.optInt("tweaks_hold_tab"))
            }

            var restoredStreak = false
            var askBattery = false
            if (root.has("streak_renew_enabled")) {
                val requested = root.optBoolean("streak_renew_enabled")
                val ignoring = BackgroundPowerPrompt.isIgnoringRestrictions(context)
                StreakRenewSettings.setEnabled(context, requested && ignoring)
                StreakRenewSettings.setEnablePending(context, requested && !ignoring)
                restoredStreak = true
                askBattery = requested && !ignoring
            }
            if (root.has("streak_renew_seconds_of_day")) {
                StreakRenewSettings.setSecondsOfDay(
                    context,
                    root.optInt(
                        "streak_renew_seconds_of_day",
                        StreakRenewSettings.DEFAULT_SECONDS_OF_DAY,
                    ),
                )
            }
            if (root.has("streak_renew_message_text")) {
                StreakRenewSettings.setMessageText(
                    context,
                    root.optString("streak_renew_message_text", ""),
                )
            }
            if (root.has("streak_renew_conversations")) {
                val stored = root.optString("streak_renew_conversations", "")
                val ids = stored.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
                StreakRenewSettings.setConversations(context, ids)
            }
            if (root.has("streak_renew_send_mode")) {
                StreakRenewSettings.setSendMode(
                    context,
                    root.optInt("streak_renew_send_mode", StreakRenewSettings.MODE_TEXT),
                )
            }
            if (root.has("streak_renew_sticker_id")) {
                val stickerId = root.optString("streak_renew_sticker_id", "")
                val stickerLabel = root.optString("streak_renew_sticker_label", stickerId)
                StreakRenewSettings.setSticker(context, stickerId, stickerLabel)
            }
            if (root.has("streak_renew_retry_attempts")) {
                StreakRenewSettings.setRetryAttempts(
                    context,
                    root.optInt(
                        "streak_renew_retry_attempts",
                        StreakRenewSettings.DEFAULT_RETRY_ATTEMPTS,
                    ),
                )
            }
            if (restoredStreak) {
                StreakRenewBridge.scheduleCheck(context)
                BackgroundPowerPrompt.resetPrompt(context)
            }
            if (root.has("flag_overrides")) {
                val flags = root.optJSONObject("flag_overrides")
                val overrides = LinkedHashMap<String, String>()
                if (flags != null) {
                    val names = flags.keys()
                    while (names.hasNext()) {
                        val key = names.next()
                        val value: String? = optStringOrNull(flags, key)
                        if (value != null) overrides.put(key, value)
                    }
                }
                replaceFlagOverrides(context, overrides)
            }

            HandleSettings.flush(context)
            return Imported(true, fontMissing, askBattery)
        } catch (e: JSONException) {
            Debug.print("settings: invalid file (" + e + ")" + Debug.by(4))
            return Imported(false, null)
        }
    }

    /**
     * The imported fonts themselves, gzipped and base64'd into the file. A font is the one part of
     * the settings that cannot be rebuilt from a name, and no storage location survives an
     * uninstall on every ROM, so the backup carries the bytes.
     */
    private fun fonts(context: Context): JSONArray {
        val fonts = JSONArray()
        var carried = 0L
        for (name in fontNames(context)) {
            val raw = fontBytes(context, name)
            if (raw == null) {
                Debug.print("settings: font " + name + " is too heavy for the export")
                continue
            }
            val packed = gzip(raw) ?: continue
            if (carried + packed.size > MAX_FONTS_BYTES) {
                Debug.print("settings: font " + name + " exceeds the export budget")
                continue
            }
            carried += packed.size
            val entry = JSONObject()
            entry.put("name", name)
            entry.put("gzip", true)
            entry.put("data", Base64.encodeToString(packed, Base64.NO_WRAP))
            fonts.put(entry)
        }
        return fonts
    }

    /**
     * Writes the fonts a backup carries back into the working directory. A plain base64 entry,
     * which the first build wrote, is accepted as well as the gzipped one written now.
     */
    private fun restoreFonts(context: Context, root: JSONObject) {
        val fonts = root.optJSONArray("fonts") ?: return
        for (index in 0 until fonts.length()) {
            val entry = fonts.optJSONObject(index) ?: continue
            val name: String? = optStringOrNull(entry, "name")
            val data: String? = optStringOrNull(entry, "data")
            if (name == null || data == null) continue
            var bytes = decodeFont(name, data) ?: continue
            if (entry.optBoolean("gzip", false)) {
                val unpacked = gunzip(bytes)
                if (unpacked == null) {
                    Debug.print("settings: font " + name + " will not unpack")
                    continue
                }
                bytes = unpacked
            }
            if (fontRestore(context, name, bytes) == null) {
                Debug.print("settings: font " + name + " is not a font file")
            }
        }
    }

    private fun decodeFont(name: String, data: String): ByteArray? {
        try {
            return Base64.decode(data, Base64.DEFAULT)
        } catch (_: IllegalArgumentException) {
            Debug.print("settings: font " + name + " is not readable")
        } catch (_: OutOfMemoryError) {
            Debug.print("settings: font " + name + " is not readable")
        }
        return null
    }

    private fun gzip(raw: ByteArray): ByteArray? {
        try {
            val out = ByteArrayOutputStream(raw.size / 2 + 64)
            out.use {
                GZIPOutputStream(it).use { zip ->
                    zip.write(raw)
                    zip.finish()
                }
                return it.toByteArray()
            }
        } catch (_: IOException) {
            return null
        }
    }

    private fun gunzip(packed: ByteArray): ByteArray? {
        try {
            GZIPInputStream(ByteArrayInputStream(packed)).use { zip ->
                val out = ByteArrayOutputStream(packed.size * 2)
                zip.copyTo(out)
                return out.toByteArray()
            }
        } catch (_: IOException) {
            return null
        }
    }

    private fun optStringOrNull(obj: JSONObject, name: String): String? {
        if (!obj.has(name)) return null
        return obj.optString(name, "")
    }

    private fun applyRange(context: Context, root: JSONObject, prefix: String, views: Boolean) {
        val minKey = prefix + "_min"
        val maxKey = prefix + "_max"
        if (!root.has(minKey) || !root.has(maxKey)) return
        val min = root.optLong(minKey, -1)
        val max = root.optLong(maxKey, -1)
        if (min < 0 || max < min) return
        if (views) {
            FeedFilterSettings.setViewsRange(context, min, max)
        } else {
            FeedFilterSettings.setLikesRange(context, min, max)
        }
    }
}
