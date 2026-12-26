package app.onlynazril.extension.tiktok.settings

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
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

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.util.LinkedHashMap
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
            if (imported.ok) RestartPrompt.askNow(activity)
        }
        return true
    }

    /** What an import did, and the font it named but could not find on this device. */
    private class Imported(@JvmField val ok: Boolean, @JvmField val fontMissing: String?)

    private fun write(context: Context, uri: Uri): Boolean {
        var out: OutputStream? = null
        try {
            out = context.getContentResolver().openOutputStream(uri, "wt")
            if (out == null) return false
            out.write(utf8Bytes(toJson(context)))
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
        } finally {
            if (out != null) {
                try {
                    out.close()
                } catch (_: IOException) {
                }
            }
        }
    }

    private fun utf8Bytes(value: String): ByteArray {
        val buffer = StandardCharsets.UTF_8.encode(value)
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)
        return bytes
    }

    private fun read(context: Context, uri: Uri): Imported {
        var input: InputStream? = null
        try {
            input = context.getContentResolver().openInputStream(uri)
            if (input == null) return Imported(false, null)
            val buffer = ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            var total = 0
            var count = input.read(chunk)
            while (count != -1) {
                total += count
                if (total > MAX_BYTES) {
                    Debug.print("settings: file is larger than " + MAX_BYTES + " bytes")
                    return Imported(false, null)
                }
                buffer.write(chunk, 0, count)
                count = input.read(chunk)
            }
            return apply(context, buffer.toString(StandardCharsets.UTF_8.name()))
        } catch (e: IOException) {
            Debug.print("settings: import failed (" + e + ")" + Debug.by(4))
            return Imported(false, null)
        } catch (e: SecurityException) {
            Debug.print("settings: import failed (" + e + ")" + Debug.by(4))
            return Imported(false, null)
        } finally {
            if (input != null) {
                try {
                    input.close()
                } catch (_: IOException) {
                }
            }
        }
    }

    private fun toJson(context: Context): String {
        val root = JSONObject()
        root.put("version", VERSION)

        root.put("handle_enabled", HandleSettings.isEnabled(context))
        root.put("region_enabled", HandleSettings.isRegionEnabled(context))
        root.put("region_name", HandleSettings.isRegionName(context))
        root.put("post_time_enabled", HandleSettings.isPostTimeEnabled(context))
        root.put("post_time_compact", HandleSettings.isCompactEnabled(context))
        root.put("clock", HandleSettings.isClockEnabled(context))
        root.put("date_format", HandleSettings.dateFormat(context).stored)
        root.put("date_pattern", HandleSettings.customDatePattern(context))
        root.put("surface_feed", HandleSettings.isSurfaceEnabled(context, Surfaces.FEED))
        root.put("surface_comments", HandleSettings.isSurfaceEnabled(context, Surfaces.COMMENTS))

        val views = FeedFilterSettings.minMaxViews()
        val likes = FeedFilterSettings.minMaxLikes()
        root.put("feed_filter_ads", FeedFilterSettings.isAdsEnabled(context))
        root.put("feed_filter_survey", FeedFilterSettings.isSurveyEnabled(context))
        root.put("feed_filter_live", FeedFilterSettings.isLiveEnabled(context))
        root.put("feed_filter_drama", FeedFilterSettings.isDramaEnabled(context))
        root.put("feed_filter_shop", FeedFilterSettings.isShopEnabled(context))
        root.put("feed_filter_views_min", views[0])
        root.put("feed_filter_views_max", views[1])
        root.put("feed_filter_likes_min", likes[0])
        root.put("feed_filter_likes_max", likes[1])

        root.put("speed_up_only", SpeedOnlySettings.isEnabled(context))
        root.put("resume_playback_enabled", ResumePlaybackSettings.isEnabled(context))
        root.put("resume_playback_start_s", ResumePlaybackSettings.startSeconds(context))
        root.put("resume_playback_end_s", ResumePlaybackSettings.endSeconds(context))

        root.put("captcha_hide_enabled", CaptchaSettings.isEnabled(context))
        root.put("remove_contacts_popup", ContactsSettings.isEnabled(context))
        root.put("comment_copy_without_username", CommentCopySettings.isEnabled(context))
        root.put("comment_translate_enabled", CommentTranslateSettings.isEnabled(context))
        root.put("always_show_seekbar", AlwaysShowSeekBarSettings.isEnabled(context))
        root.put("zoom_out_video_enabled", ZoomOutSettings.isEnabled(context))
        root.put("zoom_out_scale_percent", ZoomOutSettings.scalePercent(context))
        root.put("zoom_out_vertical_position", ZoomOutSettings.verticalPosition(context))
        root.put("custom_font_enabled", fontEnabled(context))
        val font = fontStoredSelection(context)
        if (font != null) root.put("custom_font_selected", font)
        val fonts = fonts(context)
        if (fonts.length() > 0) root.put("fonts", fonts)

        root.put("download_enabled", DownloadSettings.isEnabled(context))
        root.put("download_no_watermark", DownloadSettings.isNoWatermarkEnabled(context))
        root.put("download_every_sheet", DownloadSettings.isEverySheetEnabled(context))
        root.put("download_best_quality", DownloadSettings.isBestQualityEnabled(context))

        root.put("profile_bg_enabled", ProfileBgSettings.isEnabled(context))
        root.put("keep_screen_enabled", KeepScreenSettings.isEnabled(context))
        root.put("refresh_rate_fps", RefreshRateSettings.fps(context))
        root.put("keep_refresh_rate", RefreshRateSettings.isKeepRefreshRateEnabled(context))
        root.put("pause_image_search_disabled", PauseImageSearchSettings.isDisabled(context))
        root.put("feed_search_hidden", FeedSearchSettings.isHidden(context))
        root.put("search_animation_enabled", FeedSearchSettings.isSearchAnimationEnabled(context))
        root.put("profile_avatar_left", FeedSearchSettings.isProfileAvatarLeftEnabled(context))
        root.put("improve_app_startup_enabled", FeedSearchSettings.isAppStartupEnabled(context))
        root.put("lite_mode_startup_enabled", FeedSearchSettings.isLiteModeEnabled(context))
        root.put("comment_media_enabled", FeedSearchSettings.isCommentMediaEnabled(context))
        root.put("speed_3x_enabled", FeedSearchSettings.isSpeed3xEnabled(context))
        root.put("background_play_enabled", FeedSearchSettings.isBackgroundPlayEnabled(context))
        root.put("creator_hd_enabled", FeedSearchSettings.isCreatorHdEnabled(context))
        root.put("tweaks_hold_tab", HoldTweaksSettings.target(context))
        root.put("copy_handle_on_hold", HandleSettings.isCopyOnHoldEnabled(context))

        val flags = JSONObject()
        val entries = flagOverrides().entries.iterator()
        while (entries.hasNext()) {
            val entry = entries.next()
            flags.put(entry.key, entry.value)
        }
        root.put("flag_overrides", flags)
        return root.toString(2)
    }

    private fun apply(context: Context, json: String): Imported {
        var fontMissing: String? = null
        try {
            val root = JSONObject(json)
            if (root.optInt("version", VERSION) > VERSION) return Imported(false, null)

            if (root.has("handle_enabled")) {
                HandleSettings.setEnabled(context, root.optBoolean("handle_enabled"))
            }
            if (root.has("region_enabled")) {
                HandleSettings.setRegionEnabled(context, root.optBoolean("region_enabled"))
            }
            if (root.has("region_name")) {
                HandleSettings.setRegionName(context, root.optBoolean("region_name"))
            }
            if (root.has("post_time_enabled")) {
                HandleSettings.setPostTimeEnabled(context, root.optBoolean("post_time_enabled"))
            }
            if (root.has("post_time_compact")) {
                HandleSettings.setCompactEnabled(context, root.optBoolean("post_time_compact"))
            }
            if (root.has("clock")) {
                HandleSettings.setClockEnabled(context, root.optBoolean("clock"))
            } else if (root.has("comment_clock")) {
                // Backups written while the switch was comment-only.
                HandleSettings.setClockEnabled(context, root.optBoolean("comment_clock"))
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
            if (root.has("surface_feed")) {
                HandleSettings.setSurfaceEnabled(
                    context,
                    Surfaces.FEED,
                    root.optBoolean("surface_feed"),
                )
            }
            if (root.has("surface_comments")) {
                HandleSettings.setSurfaceEnabled(
                    context,
                    Surfaces.COMMENTS,
                    root.optBoolean("surface_comments"),
                )
            }

            if (root.has("feed_filter_ads")) {
                FeedFilterSettings.setAdsEnabled(context, root.optBoolean("feed_filter_ads"))
            }
            if (root.has("feed_filter_survey")) {
                FeedFilterSettings.setSurveyEnabled(context, root.optBoolean("feed_filter_survey"))
            }
            if (root.has("feed_filter_live")) {
                FeedFilterSettings.setLiveEnabled(context, root.optBoolean("feed_filter_live"))
            }
            if (root.has("feed_filter_drama")) {
                FeedFilterSettings.setDramaEnabled(context, root.optBoolean("feed_filter_drama"))
            }
            if (root.has("feed_filter_shop")) {
                FeedFilterSettings.setShopEnabled(context, root.optBoolean("feed_filter_shop"))
            }
            applyRange(context, root, "feed_filter_views", true)
            applyRange(context, root, "feed_filter_likes", false)

            if (root.has("speed_up_only")) {
                SpeedOnlySettings.setEnabled(context, root.optBoolean("speed_up_only"))
            }
            if (root.has("resume_playback_enabled")) {
                ResumePlaybackSettings.setEnabled(
                    context,
                    root.optBoolean("resume_playback_enabled"),
                )
            }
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

            if (root.has("captcha_hide_enabled")) {
                CaptchaSettings.setEnabled(context, root.optBoolean("captcha_hide_enabled"))
            }
            if (root.has("remove_contacts_popup")) {
                ContactsSettings.setEnabled(context, root.optBoolean("remove_contacts_popup"))
            }
            if (root.has("comment_copy_without_username")) {
                CommentCopySettings.setEnabled(
                    context,
                    root.optBoolean("comment_copy_without_username"),
                )
            }
            if (root.has("comment_translate_enabled")) {
                CommentTranslateSettings.setEnabled(
                    context,
                    root.optBoolean("comment_translate_enabled"),
                )
            }
            if (root.has("always_show_seekbar")) {
                AlwaysShowSeekBarSettings.setEnabled(
                    context,
                    root.optBoolean("always_show_seekbar"),
                )
            }
            if (root.has("zoom_out_video_enabled")) {
                ZoomOutSettings.setEnabled(
                    context,
                    root.optBoolean("zoom_out_video_enabled"),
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

            if (root.has("download_enabled")) {
                DownloadSettings.setEnabled(context, root.optBoolean("download_enabled"))
            }
            if (root.has("download_no_watermark")) {
                DownloadSettings.setNoWatermarkEnabled(
                    context,
                    root.optBoolean("download_no_watermark"),
                )
            }
            if (root.has("download_every_sheet")) {
                DownloadSettings.setEverySheetEnabled(
                    context,
                    root.optBoolean("download_every_sheet"),
                )
            }
            if (root.has("download_best_quality")) {
                DownloadSettings.setBestQualityEnabled(
                    context,
                    root.optBoolean("download_best_quality"),
                )
            }

            if (root.has("profile_bg_enabled")) {
                ProfileBgSettings.setEnabled(context, root.optBoolean("profile_bg_enabled"))
            }
            if (root.has("keep_screen_enabled")) {
                KeepScreenSettings.setEnabled(context, root.optBoolean("keep_screen_enabled"))
            }
            if (root.has("refresh_rate_fps")) {
                RefreshRateSettings.setFps(context, root.optInt("refresh_rate_fps"))
            }
            if (root.has("keep_refresh_rate")) {
                RefreshRateSettings.setKeepRefreshRateEnabled(
                    context,
                    root.optBoolean("keep_refresh_rate"),
                )
            }
            if (root.has("pause_image_search_disabled")) {
                PauseImageSearchSettings.setDisabled(
                    context,
                    root.optBoolean("pause_image_search_disabled"),
                )
            }
            if (root.has("feed_search_hidden")) {
                FeedSearchSettings.setHidden(context, root.optBoolean("feed_search_hidden"))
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
            if (root.has("profile_avatar_left")) {
                FeedSearchSettings.setProfileAvatarLeftEnabled(
                    context,
                    root.optBoolean("profile_avatar_left"),
                )
            }
            if (root.has("improve_app_startup_enabled")) {
                FeedSearchSettings.setAppStartupEnabled(
                    context,
                    root.optBoolean("improve_app_startup_enabled"),
                )
            }
            if (root.has("lite_mode_startup_enabled")) {
                FeedSearchSettings.setLiteModeEnabled(
                    context,
                    root.optBoolean("lite_mode_startup_enabled"),
                )
            }
            if (root.has("comment_media_enabled")) {
                FeedSearchSettings.setCommentMediaEnabled(
                    context,
                    root.optBoolean("comment_media_enabled"),
                )
            }
            if (root.has("speed_3x_enabled")) {
                FeedSearchSettings.setSpeed3xEnabled(
                    context,
                    root.optBoolean("speed_3x_enabled"),
                )
            }
            if (root.has("background_play_enabled")) {
                FeedSearchSettings.setBackgroundPlayEnabled(
                    context,
                    root.optBoolean("background_play_enabled"),
                )
            }
            if (root.has("creator_hd_enabled")) {
                FeedSearchSettings.setCreatorHdEnabled(
                    context,
                    root.optBoolean("creator_hd_enabled"),
                )
            }
            if (root.has("tweaks_hold_tab")) {
                HoldTweaksSettings.setTarget(context, root.optInt("tweaks_hold_tab"))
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
            if (root.has("copy_handle_on_hold")) {
                HandleSettings.setCopyOnHoldEnabled(
                    context,
                    root.optBoolean("copy_handle_on_hold"),
                )
            }

            HandleSettings.flush(context)
            return Imported(true, fontMissing)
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
        val names = fontNames(context)
        var index = 0
        while (index < names.size) {
            val name = names.get(index)
            val raw = fontBytes(context, name)
            if (raw == null) {
                Debug.print("settings: font " + name + " is too heavy for the export")
                index++
                continue
            }
            val packed = gzip(raw)
            if (packed == null) {
                index++
                continue
            }
            if (carried + packed.size > MAX_FONTS_BYTES) {
                Debug.print("settings: font " + name + " exceeds the export budget")
                index++
                continue
            }
            carried += packed.size
            val entry = JSONObject()
            entry.put("name", name)
            entry.put("gzip", true)
            entry.put("data", Base64.encodeToString(packed, Base64.NO_WRAP))
            fonts.put(entry)
            index++
        }
        return fonts
    }

    /**
     * Writes the fonts a backup carries back into the working directory. A plain base64 entry,
     * which the first build wrote, is accepted as well as the gzipped one written now.
     */
    private fun restoreFonts(context: Context, root: JSONObject) {
        val fonts = root.optJSONArray("fonts") ?: return
        var i = 0
        while (i < fonts.length()) {
            val entry = fonts.optJSONObject(i)
            if (entry != null) {
                val name: String? = optStringOrNull(entry, "name")
                val data: String? = optStringOrNull(entry, "data")
                if (name != null && data != null) {
                    var bytes: ByteArray? = null
                    try {
                        bytes = Base64.decode(data, Base64.DEFAULT)
                    } catch (_: IllegalArgumentException) {
                        Debug.print("settings: font " + name + " is not readable")
                    } catch (_: OutOfMemoryError) {
                        Debug.print("settings: font " + name + " is not readable")
                    }
                    if (bytes != null) {
                        var skip = false
                        if (entry.optBoolean("gzip", false)) {
                            val unpacked = gunzip(bytes)
                            if (unpacked == null) {
                                Debug.print("settings: font " + name + " will not unpack")
                                skip = true
                            } else {
                                bytes = unpacked
                            }
                        }
                        if (!skip && fontRestore(context, name, bytes) == null) {
                            Debug.print("settings: font " + name + " is not a font file")
                        }
                    }
                }
            }
            i++
        }
    }

    private fun gzip(raw: ByteArray): ByteArray? {
        var out: ByteArrayOutputStream? = null
        var zip: GZIPOutputStream? = null
        try {
            out = ByteArrayOutputStream(raw.size / 2 + 64)
            zip = GZIPOutputStream(out)
            zip.write(raw)
            zip.finish()
            zip.close()
            zip = null
            return out.toByteArray()
        } catch (_: IOException) {
            return null
        } finally {
            if (zip != null) {
                try {
                    zip.close()
                } catch (_: IOException) {
                }
            }
            if (out != null) {
                try {
                    out.close()
                } catch (_: IOException) {
                }
            }
        }
    }

    private fun gunzip(packed: ByteArray): ByteArray? {
        var zip: GZIPInputStream? = null
        try {
            zip = GZIPInputStream(ByteArrayInputStream(packed))
            val out = ByteArrayOutputStream(packed.size * 2)
            val buffer = ByteArray(8192)
            var read = zip.read(buffer)
            while (read > 0) {
                out.write(buffer, 0, read)
                read = zip.read(buffer)
            }
            return out.toByteArray()
        } catch (_: IOException) {
            return null
        } finally {
            if (zip != null) {
                try {
                    zip.close()
                } catch (_: IOException) {
                }
            }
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
