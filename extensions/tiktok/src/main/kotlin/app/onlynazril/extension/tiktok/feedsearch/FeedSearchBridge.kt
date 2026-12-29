package app.onlynazril.extension.tiktok.feedsearch


import app.onlynazril.extension.tiktok.settings.FeedSearchSettings
import app.onlynazril.extension.tiktok.settings.overrideFor as flagOverride

/**
 * The bytecode guards for the search switches.
 */
object FeedSearchBridge {
    private const val SEAMLESS_SEARCH = "search_detail_seamless_transition_v1"
    private const val DETAIL_TRANSITION = "detail_saf_transition_anim"
    private const val PROFILE_LEFT = "profile_left_align"
    private const val PROFILE_LEFT_AB_GROUP = "profile_left_align_ab_group"
    private const val PROFILE_LEFT_AVATAR_MERGE = "profile_left_align_avatar_and_info_merge"
    private const val PROFILE_LEFT_PRONOUNS = "profile_left_align_pronouns"
    private const val PROFILE_LEFT_RECOMMEND = "profile_left_align_recommend_card"
    private const val PROFILE_LEFT_SMALL_AVATAR = "profile_left_align_small_avatar"
    private const val BIO_STYLE_SYMBOLS = "bio_style_symbols"
    private const val PROFILE_LEFT_SECOND_LINE = "enable_profile_left_align_second_line_two_lines_show"
    private const val PROFILE_LEFT_ADVANCE_STYLE = "profile_left_align_advance_feature_style_opt"
    private const val PROFILE_LEFT_AVATAR_AT_RIGHT = "profile_left_align_avatar_at_right_opt"
    private const val PROFILE_LEFT_AVATAR_OPT = "profile_left_align_avatar_opt"
    private const val PROFILE_LEFT_BIO_STYLE = "profile_left_align_bio_style_opt"
    private const val PROFILE_LEFT_CTA_STYLE = "profile_left_align_cta_style_opt"
    private const val PROFILE_LEFT_RELATION_FONT = "profile_left_align_relation_info_font_size_opt"
    private const val PROFILE_LEFT_LARGE_FONT = "profile_left_align_right_avatar_large_font_opt"
    private const val PROFILE_LEFT_NICKNAME = "profile_left_align_right_avatar_nickname_opt"
    private const val PROFILE_LEFT_NICKNAME_V2 = "profile_left_align_right_avatar_nickname_opt_v2"
    private const val PROFILE_LEFT_NICKNAME_WORDBREAK =
        "profile_left_align_right_avatar_nickname_wordbreak_opt"
    private const val LIVE_SPLASH = "enable_live_splash"
    private const val NORMAL_SPLASH_AD = "enable_normal_splash_ad"
    private const val NORMAL_SPLASH_AD_AB = "enable_normal_splash_ad_ab"
    private const val SPLASH_FIRST_SHOW_RETRIEVAL = "is_enable_splash_first_show_retrieval"
    private const val FEED_JATO_QUEUE_BUFFER_OPT = "feed_jato_queue_buffer_opt"
    private const val EXP_LITE_MODE_CONFIG = "exp_lite_mode_config"
    private const val LITE_MODE_VALUE = 511
    private const val COMMENT_STICKER_SIMILAR = "comment_sticker_similar"
    private const val COMMENT_PHOTO_PUBLISH = "comment_photo_publish"
    private const val COMMENT_MULTI_PHOTO_GROUP = "comment_multi_photo_group"
    private const val COMMENT_ENABLE_LIVE_PHOTO = "comment_enable_live_photo"
    private const val COMMENT_IMAGE_UPLOAD_THRESHOLD = "comment_image_upload_threshold"
    private const val COMMENT_PHOTO_COMPRESS_RATE = "comment_photo_compress_rate"
    private const val FEED_SUPPORT_3X_SPEED = "feed_support_3x_speed"
    private const val LONG_PRESS_SPEED_UP_ENABLE = "long_press_speed_up_enable"
    private const val LONG_PRESS_SPEED_UP_LOCK = "long_press_speed_up_lock"
    private const val AVTOOLS_HD_IMPORT = "avtools_enable_hd_import_resolution"
    private const val AVTOOLS_HD_RECORD = "avtools_enable_hd_record_resolution"
    private const val ENABLE_4K_IMPORT = "enable_4k_import_benchmark"
    private const val ENABLE_HIGH_QUALITY_VIDEO = "enable_high_quality_video"
    private const val DEFAULT_OPEN_HD_SWITCH = "enable_default_open_hd_video_switch"
    private const val ALLOW_LONG_VIDEO = "allow_long_video"
    private const val STUDIO_AUTO_CAPTIONS = "studio_enable_auto_captions"
    private const val STUDIO_UPLOAD_SOURCE_DIRECT = "studio_enable_upload_source_file_directly"
    private const val HIGH_QUALITY_VIDEO_INDEX = "high_quality_compile_video_size_index"
    private const val CT_AI_CAPTION = "ct_ai_caption"
    private const val SEAMLESS_LENGTH = 36
    private const val DETAIL_LENGTH = 26

    @JvmStatic
    fun hidden(): Boolean {
        try {
            return FeedSearchSettings.isHidden()
        } catch (_: Throwable) {
            return true
        }
    }

    /**
     * The More tweaks hook for the search animation and avatar alignment flags.
     */
    @JvmStatic
    fun moreTweaksBoolean(key: String?, appValue: Boolean): Boolean {
        if (key == null) return appValue
        val seamless = key.length == SEAMLESS_LENGTH && SEAMLESS_SEARCH == key
        val profileLeftTrue = PROFILE_LEFT_SECOND_LINE == key ||
            PROFILE_LEFT_ADVANCE_STYLE == key ||
            PROFILE_LEFT_AVATAR_OPT == key ||
            PROFILE_LEFT_BIO_STYLE == key ||
            PROFILE_LEFT_CTA_STYLE == key ||
            PROFILE_LEFT_RELATION_FONT == key
        val profileLeftFalse = PROFILE_LEFT_AVATAR_AT_RIGHT == key ||
            PROFILE_LEFT_LARGE_FONT == key ||
            PROFILE_LEFT_NICKNAME == key ||
            PROFILE_LEFT_NICKNAME_V2 == key ||
            PROFILE_LEFT_NICKNAME_WORDBREAK == key
        val liveSplash = LIVE_SPLASH == key
        val splashAd = NORMAL_SPLASH_AD == key || NORMAL_SPLASH_AD_AB == key
        val splashFirstShow = SPLASH_FIRST_SHOW_RETRIEVAL == key
        val commentStickerSimilar = COMMENT_STICKER_SIMILAR == key
        val speed3x = FEED_SUPPORT_3X_SPEED == key ||
            LONG_PRESS_SPEED_UP_ENABLE == key
        val creatorHd = AVTOOLS_HD_IMPORT == key ||
            AVTOOLS_HD_RECORD == key ||
            ENABLE_4K_IMPORT == key ||
            ENABLE_HIGH_QUALITY_VIDEO == key ||
            DEFAULT_OPEN_HD_SWITCH == key ||
            ALLOW_LONG_VIDEO == key ||
            STUDIO_AUTO_CAPTIONS == key ||
            STUDIO_UPLOAD_SOURCE_DIRECT == key
        if (!seamless && !profileLeftTrue && !profileLeftFalse && !liveSplash && !splashAd &&
            !splashFirstShow && !commentStickerSimilar && !speed3x && !creatorHd
        ) {
            return appValue
        }
        try {
            if (seamless && FeedSearchSettings.isSearchAnimationEnabled()) return true
            if (FeedSearchSettings.isProfileAvatarLeftEnabled()) {
                if (profileLeftTrue) return true
                if (profileLeftFalse) return false
            }
            if (commentStickerSimilar && FeedSearchSettings.isCommentMediaEnabled()) return true
            if (speed3x && FeedSearchSettings.isSpeed3xEnabled()) return true
            if (creatorHd && FeedSearchSettings.isCreatorHdEnabled()) return true
            if ((liveSplash || splashAd || splashFirstShow) &&
                FeedSearchSettings.isAppStartupEnabled()
            ) {
                return false
            }
            val override = flagOverride(key) ?: return appValue
            val text = (override.trim { it <= ' ' }).lowercase()
            if (text == "true" || text == "1"
                || text == "on" || text == "yes"
            ) {
                return true
            }
            if (text == "false" || text == "0"
                || text == "off" || text == "no"
            ) {
                return false
            }
        } catch (_: Throwable) {
        }
        return appValue
    }

    /**
     * The More tweaks hook for the int-backed transition flags.
     */
    @JvmStatic
    fun moreTweaksInt(key: String?, appValue: Int): Int {
        if (key == null) return appValue
        val seamless = key.length == SEAMLESS_LENGTH && SEAMLESS_SEARCH == key
        val quick = !seamless && key.length == DETAIL_LENGTH && DETAIL_TRANSITION == key
        val jatoBuffer = FEED_JATO_QUEUE_BUFFER_OPT == key
        val splashFirstShow = SPLASH_FIRST_SHOW_RETRIEVAL == key
        val liteMode = EXP_LITE_MODE_CONFIG == key
        val commentPhotoPublish = COMMENT_PHOTO_PUBLISH == key
        val commentMultiPhoto = COMMENT_MULTI_PHOTO_GROUP == key
        val commentLivePhoto = COMMENT_ENABLE_LIVE_PHOTO == key
        val commentUploadThreshold = COMMENT_IMAGE_UPLOAD_THRESHOLD == key
        val commentCompressRate = COMMENT_PHOTO_COMPRESS_RATE == key
        val speedUpLock = LONG_PRESS_SPEED_UP_LOCK == key
        val profileLeft = PROFILE_LEFT == key
        val profileLeftAbGroup = PROFILE_LEFT_AB_GROUP == key
        val profileLeftMerge = PROFILE_LEFT_AVATAR_MERGE == key
        val profileLeftPronouns = PROFILE_LEFT_PRONOUNS == key
        val profileLeftRecommend = PROFILE_LEFT_RECOMMEND == key
        val profileLeftSmallAvatar = PROFILE_LEFT_SMALL_AVATAR == key
        val bioStyleSymbols = BIO_STYLE_SYMBOLS == key
        val highQualityIndex = HIGH_QUALITY_VIDEO_INDEX == key
        val aiCaption = CT_AI_CAPTION == key
        if (!seamless && !quick && !jatoBuffer && !splashFirstShow && !liteMode &&
            !commentPhotoPublish && !commentMultiPhoto && !commentLivePhoto &&
            !commentUploadThreshold && !commentCompressRate && !speedUpLock &&
            !profileLeft && !profileLeftAbGroup && !profileLeftMerge && !profileLeftPronouns &&
            !profileLeftRecommend && !profileLeftSmallAvatar && !bioStyleSymbols &&
            !highQualityIndex && !aiCaption
        ) {
            return appValue
        }
        try {
            if (seamless && FeedSearchSettings.isSearchAnimationEnabled()) return 1
            if (quick && FeedSearchSettings.isSearchAnimationEnabled()) return 1
            if (FeedSearchSettings.isAppStartupEnabled()) {
                if (jatoBuffer) return 1
                if (splashFirstShow) return 0
            }
            if (liteMode && FeedSearchSettings.isLiteModeEnabled()) return LITE_MODE_VALUE
            if (FeedSearchSettings.isCommentMediaEnabled()) {
                if (commentPhotoPublish) return 5
                if (commentMultiPhoto) return 2
                if (commentLivePhoto) return 1
                if (commentUploadThreshold) return 10
                if (commentCompressRate) return 95
            }
            if (speedUpLock && FeedSearchSettings.isSpeed3xEnabled()) return 120
            if (FeedSearchSettings.isProfileAvatarLeftEnabled()) {
                if (profileLeft) return 1
                if (profileLeftAbGroup) return 11
                if (profileLeftMerge) return 1
                if (profileLeftPronouns) return 1
                if (profileLeftRecommend) return 1
                if (profileLeftSmallAvatar) return 0
                if (bioStyleSymbols) return 1
            }
            if (FeedSearchSettings.isCreatorHdEnabled()) {
                if (highQualityIndex) return 7
                if (aiCaption) return 1
            }
            val override = flagOverride(key) ?: return appValue
            return (override.trim { it <= ' ' }).toInt()
        } catch (_: Throwable) {
        }
        return appValue
    }



}
