@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.feed

import android.content.Context
import android.view.View
import android.widget.LinearLayout

import app.onlynazril.extension.tiktok.settings.PostDateFormat
import app.onlynazril.extension.tiktok.settings.ZoomOutSettings
import app.onlynazril.extension.tiktok.ui.components.ActionView
import app.onlynazril.extension.tiktok.ui.components.ChoiceAction
import app.onlynazril.extension.tiktok.ui.components.NumberAction
import app.onlynazril.extension.tiktok.ui.components.RangeAction
import app.onlynazril.extension.tiktok.ui.components.RowView
import app.onlynazril.extension.tiktok.ui.components.SectionHeader
import app.onlynazril.extension.tiktok.ui.components.SettingRow
import app.onlynazril.extension.tiktok.ui.components.ToggleView
import app.onlynazril.extension.tiktok.ui.pages.support.RowEnabledSlot
import app.onlynazril.extension.tiktok.ui.pages.support.StateSink
import app.onlynazril.extension.tiktok.ui.pages.support.ToggleSlot
import app.onlynazril.extension.tiktok.ui.pages.support.VisibilitySlot
import app.onlynazril.extension.tiktok.ui.theme.Tokens

/** Renders [FeedUiState] into the Feed page rows; it never reads settings or runs actions. */
internal class FeedPageView(
    private val context: Context,
    private val content: LinearLayout,
) : StateSink<FeedUiState> {
    private var events: FeedEvents? = null
    private var handleMaster: ToggleSlot? = null
    private var copyOnHold: ToggleSlot? = null
    private var feedSurface: ToggleSlot? = null
    private var feedSurfaceRow: RowEnabledSlot? = null
    private var commentsSurface: ToggleSlot? = null
    private var commentsSurfaceRow: RowEnabledSlot? = null
    private var postTime: ToggleSlot? = null
    private var compactTime: ToggleSlot? = null
    private var compactRow: RowEnabledSlot? = null
    private var dateRow: RowEnabledSlot? = null
    private var dateAction: ActionView? = null
    private var patternRow: RowEnabledSlot? = null
    private var patternVisibility: VisibilitySlot? = null
    private var clockTime: ToggleSlot? = null
    private var clockRow: RowEnabledSlot? = null
    private var adsFiltered: ToggleSlot? = null
    private var surveyFiltered: ToggleSlot? = null
    private var liveFiltered: ToggleSlot? = null
    private var dramaFiltered: ToggleSlot? = null
    private var shopFiltered: ToggleSlot? = null
    private var seekBar: ToggleSlot? = null
    private var zoomOut: ToggleSlot? = null
    private var zoomScaleRow: RowEnabledSlot? = null
    private var zoomPositionRow: RowEnabledSlot? = null
    private var resume: ToggleSlot? = null
    private var resumeStartRow: RowEnabledSlot? = null
    private var resumeEndRow: RowEnabledSlot? = null
    private var speedUpOnly: ToggleSlot? = null
    private var pauseImageSearch: ToggleSlot? = null
    private var feedSearch: ToggleSlot? = null
    private var hasBoundDateFormat = false
    private var boundDateFormatIndex = 0

    fun build(listener: FeedEvents, initialState: FeedUiState) {
        if (events != null) return
        events = listener
        buildName(initialState)
        buildFeedFilter(initialState)
        buildVideo(initialState)
        buildResume(initialState)
        buildOtherToggles()
    }

    private interface ToggleAction {
        fun onCheckedChanged(checked: Boolean)
    }

    private fun toggleWith(action: ToggleAction): ToggleView {
        val view = ToggleView(context)
        view.setOnCheckedChangeListener(object : ToggleView.OnCheckedChangeListener {
            override fun onCheckedChanged(checked: Boolean) {
                action.onCheckedChanged(checked)
            }
        })
        return view
    }

    private fun buildName(initial: FeedUiState) {
        content.addView(SectionHeader.create(context, "Name"))
        val master = toggleWith(object : ToggleAction {
            override fun onCheckedChanged(checked: Boolean) {
                val current = events
                if (current != null) current.onHandleEnabledChanged(checked)
            }
        })
        handleMaster = ToggleSlot(master)
        content.addView(
            RowView(
                context,
                "Handle stamp",
                "Only the @handle. The region and the post time have their own switches below.",
                master,
            ),
        )

        content.addView(SettingRow.divider(context))
        val copy = toggleWith(object : ToggleAction {
            override fun onCheckedChanged(checked: Boolean) {
                val current = events
                if (current != null) current.onCopyOnHoldChanged(checked)
            }
        })
        copyOnHold = ToggleSlot(copy)
        content.addView(
            RowView(
                context,
                "Copy handle on hold",
                "Hold the name on a feed video or comment to copy its handle. "
                    + "Off leaves the hold to TikTok.",
                copy,
            ),
        )

        var surfaceIndex = 0
        while (surfaceIndex < FEED_SURFACE_ROWS.size) {
            val surfaceRow = FEED_SURFACE_ROWS[surfaceIndex]
            content.addView(SettingRow.divider(context))
            val toggle = toggleWith(object : ToggleAction {
                override fun onCheckedChanged(checked: Boolean) {
                    val current = events
                    if (current != null) current.onSurfaceChanged(surfaceRow[0], checked)
                }
            })
            val row = RowView(
                context,
                surfaceRow[1],
                surfaceRow[2],
                toggle,
            )
            if (surfaceIndex == 0) {
                feedSurface = ToggleSlot(toggle)
                feedSurfaceRow = RowEnabledSlot(row)
            } else {
                commentsSurface = ToggleSlot(toggle)
                commentsSurfaceRow = RowEnabledSlot(row)
            }
            content.addView(row)
            surfaceIndex++
        }

        content.addView(SettingRow.divider(context))
        content.addView(
            RowView(
                context,
                "Display country",
                "Show the country after the time. Off hides it; Code is the two-letter code; "
                    + "Name follows the app language.",
                ChoiceAction.create(
                    context,
                    "Display country",
                    "Name follows the app language.",
                    FEED_REGION_MODES,
                    regionDetails(),
                    initial.regionMode,
                    object : ChoiceAction.OnChoiceChangeListener {
                        override fun onChoiceChanged(index: Int) {
                            val current = events
                            if (current != null) current.onRegionModeChanged(index)
                        }
                    },
                ),
            ),
        )
        content.addView(SettingRow.divider(context))

        val postToggle = toggleWith(object : ToggleAction {
            override fun onCheckedChanged(checked: Boolean) {
                val current = events
                if (current != null) current.onPostTimeChanged(checked)
            }
        })
        postTime = ToggleSlot(postToggle)
        val compactToggle = toggleWith(object : ToggleAction {
            override fun onCheckedChanged(checked: Boolean) {
                val current = events
                if (current != null) current.onCompactTimeChanged(checked)
            }
        })
        compactTime = ToggleSlot(compactToggle)
        val compact = RowView(
            context,
            "Compact time units",
            "Remove the space between the number and the unit: 2h, 2mnt. Off keeps the "
                + "language's own spacing.",
            compactToggle,
        )
        compactRow = RowEnabledSlot(compact)

        val patternEditor = ActionView(
            context,
            "Edit",
            object : Runnable {
                override fun run() {
                    val current = events
                    if (current != null) current.onEditPattern()
                }
            },
        )
        val pattern = RowView(
            context,
            "Custom pattern",
            "A SimpleDateFormat pattern, checked against a real date before it is saved.",
            patternEditor,
        )
        patternRow = RowEnabledSlot(pattern)
        val patternGroup = LinearLayout(context)
        patternGroup.setOrientation(LinearLayout.VERTICAL)
        patternGroup.addView(SettingRow.divider(context))
        patternGroup.addView(pattern)
        patternVisibility = VisibilitySlot(patternGroup)

        val dateChoice = ChoiceAction.create(
            context,
            "Date format",
            "Auto adds the year for posts and comments from another year.",
            PostDateFormat.labels(),
            object : ChoiceAction.Details {
                override fun get(): Array<String>? {
                    val current = events
                    if (current == null) return null
                    return current.dateDetails()
                }
            },
            initial.dateFormatIndex,
            object : ChoiceAction.OnChoiceChangeListener {
                override fun onChoiceChanged(index: Int) {
                    val current = events
                    if (current != null) current.onDateFormatChanged(index)
                }
            },
        )
        dateAction = dateChoice
        val date = RowView(
            context,
            "Date format",
            "How a post or comment older than a week is written. Auto follows the app "
                + "language and adds the year once the post is from another year; Custom "
                + "asks for a pattern right below.",
            dateChoice,
        )
        dateRow = RowEnabledSlot(date)

        val clockToggle = toggleWith(object : ToggleAction {
            override fun onCheckedChanged(checked: Boolean) {
                val current = events
                if (current != null) current.onClockChanged(checked)
            }
        })
        clockTime = ToggleSlot(clockToggle)
        val clock = RowView(
            context,
            "Hour in dates",
            "Show the hour and minute next to the date, on a post and on a comment, once it "
                + "is four weeks old. Recent items keep their relative age.",
            clockToggle,
        )
        clockRow = RowEnabledSlot(clock)

        content.addView(
            RowView(
                context,
                "Post time",
                "Show when the video was posted, even when TikTok hides it. Comments are dated the "
                    + "same way. Off leaves comments as TikTok wrote them and removes the time in "
                    + "the feed, including TikTok's own. Other languages use CLDR wording, so the "
                    + "text may differ slightly from TikTok's own.",
                postToggle,
            ),
        )
        content.addView(SettingRow.divider(context))
        content.addView(compact)
        content.addView(SettingRow.divider(context))
        content.addView(date)
        content.addView(patternGroup)
        content.addView(SettingRow.divider(context))
        content.addView(clock)
    }

    private fun regionDetails(): Array<String>? {
        val current = events
        if (current == null) return null
        return current.regionDetails()
    }

    private fun buildFeedFilter(initial: FeedUiState) {
        content.addView(
            SectionHeader.withInfo(
                context,
                "Feed filter",
                "About the feed filter ranges",
                object : Runnable {
                    override fun run() {
                        val current = events
                        if (current != null) current.onFeedFilterInfo()
                    }
                },
            ),
        )
        val ads = toggleWith(object : ToggleAction {
            override fun onCheckedChanged(checked: Boolean) {
                val current = events
                if (current != null) current.onAdsFilteredChanged(checked)
            }
        })
        adsFiltered = ToggleSlot(ads)
        content.addView(
            RowView(
                context,
                "Remove ads",
                "Drop ads and promotional-music posts from the feed.",
                ads,
            ),
        )
        content.addView(SettingRow.divider(context))
        val survey = toggleWith(object : ToggleAction {
            override fun onCheckedChanged(checked: Boolean) {
                val current = events
                if (current != null) current.onSurveyFilteredChanged(checked)
            }
        })
        surveyFiltered = ToggleSlot(survey)
        content.addView(
            RowView(
                context,
                "Filter survey cards",
                "Hide TikTok's survey cards from the feed.",
                survey,
            ),
        )
        content.addView(SettingRow.divider(context))
        val live = toggleWith(object : ToggleAction {
            override fun onCheckedChanged(checked: Boolean) {
                val current = events
                if (current != null) current.onLiveFilteredChanged(checked)
            }
        })
        liveFiltered = ToggleSlot(live)
        content.addView(
            RowView(
                context,
                "Filter LIVE",
                "Hide LIVE videos and the LIVE entry from the feed.",
                live,
            ),
        )
        content.addView(SettingRow.divider(context))
        val drama = toggleWith(object : ToggleAction {
            override fun onCheckedChanged(checked: Boolean) {
                val current = events
                if (current != null) current.onDramaFilteredChanged(checked)
            }
        })
        dramaFiltered = ToggleSlot(drama)
        content.addView(
            RowView(
                context,
                "Filter drama",
                "Hide mini-drama and series videos from the feed.",
                drama,
            ),
        )
        content.addView(SettingRow.divider(context))
        val shop = toggleWith(object : ToggleAction {
            override fun onCheckedChanged(checked: Boolean) {
                val current = events
                if (current != null) current.onShopFilteredChanged(checked)
            }
        })
        shopFiltered = ToggleSlot(shop)
        content.addView(
            RowView(
                context,
                "Filter TikTok Shop posts",
                "Hide videos with TikTok Shop product or shop anchors from the feed.",
                shop,
            ),
        )
        content.addView(SettingRow.divider(context))
        content.addView(
            RowView(
                context,
                "Min/Max views",
                "Hide videos outside this play-count range from feed and local cache. Set the range to turn it on.",
                RangeAction.create(
                    context,
                    "Min/Max views",
                    initial.viewsMin,
                    initial.viewsMax,
                    object : RangeAction.OnRangeChangeListener {
                        override fun onRangeChanged(min: Long, max: Long) {
                            val current = events
                            if (current != null) current.onViewsRangeChanged(min, max)
                        }
                    },
                ),
            ),
        )
        content.addView(SettingRow.divider(context))
        content.addView(
            RowView(
                context,
                "Min/Max likes",
                "Hide videos outside this digg-count range from feed and local cache. Set the range to turn it on.",
                RangeAction.create(
                    context,
                    "Min/Max likes",
                    initial.likesMin,
                    initial.likesMax,
                    object : RangeAction.OnRangeChangeListener {
                        override fun onRangeChanged(min: Long, max: Long) {
                            val current = events
                            if (current != null) current.onLikesRangeChanged(min, max)
                        }
                    },
                ),
            ),
        )
    }

    private fun buildVideo(initial: FeedUiState) {
        content.addView(SectionHeader.create(context, "Video"))
        val seek = toggleWith(object : ToggleAction {
            override fun onCheckedChanged(checked: Boolean) {
                val current = events
                if (current != null) current.onSeekBarChanged(checked)
            }
        })
        seekBar = ToggleSlot(seek)
        content.addView(
            RowView(
                context,
                "Always show seekbar",
                "Show the seekbar on every video, not only long ones.",
                seek,
            ),
        )

        content.addView(SettingRow.divider(context))
        val zoom = toggleWith(object : ToggleAction {
            override fun onCheckedChanged(checked: Boolean) {
                val current = events
                if (current != null) current.onZoomOutChanged(checked)
            }
        })
        zoomOut = ToggleSlot(zoom)
        content.addView(
            RowView(
                context,
                "Zoom out video and photos",
                "Fit the whole video or photo instead of center-cropping it. The scale row "
                    + "shrinks that fitted frame by up to 10%.",
                zoom,
            ),
        )
        content.addView(SettingRow.divider(context))
        val scale = RowView(
            context,
            "Zoom-out scale",
            "Size of the fitted video: 100% keeps the exact fit, 90% makes it 0.9x "
                + "that size (10% smaller).",
            NumberAction.create(
                context,
                "Zoom-out scale",
                "90 to 100 percent of the fitted frame. 90 makes it 0.9x the fitted size.",
                "%",
                initial.zoomScalePercent.toLong(),
                object : NumberAction.OnValueChangeListener {
                    override fun onValueChanged(value: Long) {
                        val current = events
                        if (current != null) current.onZoomScaleChanged(value)
                    }
                },
                ZoomOutSettings.MIN_SCALE_PERCENT.toLong(),
                ZoomOutSettings.MAX_SCALE_PERCENT.toLong(),
            ),
        )
        zoomScaleRow = RowEnabledSlot(scale)
        content.addView(scale)
        content.addView(SettingRow.divider(context))
        val position = RowView(
            context,
            "Vertical position",
            "Where the fitted video or photo sits inside the player, clear of the status and "
                + "navigation bars. Top is the default; TikTok default leaves placement to TikTok.",
            ChoiceAction.create(
                context,
                "Vertical position",
                "Choose the vertical anchor for zoomed-out videos and photos.",
                FEED_ZOOM_POSITION_LABELS,
                initial.zoomPositionIndex,
                object : ChoiceAction.OnChoiceChangeListener {
                    override fun onChoiceChanged(index: Int) {
                        val current = events
                        if (current != null) current.onZoomPositionChanged(index)
                    }
                },
            ),
        )
        zoomPositionRow = RowEnabledSlot(position)
        content.addView(position)
    }

    private fun buildResume(initial: FeedUiState) {
        content.addView(SectionHeader.create(context, "Resume playback"))
        val resumeToggle = toggleWith(object : ToggleAction {
            override fun onCheckedChanged(checked: Boolean) {
                val current = events
                if (current != null) current.onResumeChanged(checked)
            }
        })
        resume = ToggleSlot(resumeToggle)
        val start = RowView(
            context,
            "Skip from start",
            "Seconds before a stored position is used.",
            NumberAction.create(
                context,
                "Skip from start",
                "Shorter watch does not resume; the video starts over.",
                "s",
                initial.resumeStartSeconds.toLong(),
                object : NumberAction.OnValueChangeListener {
                    override fun onValueChanged(value: Long) {
                        val current = events
                        if (current != null) current.onResumeStartChanged(value)
                    }
                },
            ),
        )
        resumeStartRow = RowEnabledSlot(start)
        val end = RowView(
            context,
            "Skip from end",
            "Seconds before the end that are not resumed.",
            NumberAction.create(
                context,
                "Skip from end",
                "A video left this close to its end starts over.",
                "s",
                initial.resumeEndSeconds.toLong(),
                object : NumberAction.OnValueChangeListener {
                    override fun onValueChanged(value: Long) {
                        val current = events
                        if (current != null) current.onResumeEndChanged(value)
                    }
                },
            ),
        )
        resumeEndRow = RowEnabledSlot(end)

        content.addView(
            RowView(
                context,
                "Resume playback",
                "Continue a video from where you stopped. The position is the one TikTok keeps; "
                    + "a video that reached its end starts over.",
                resumeToggle,
            ),
        )
        content.addView(SettingRow.divider(context))
        content.addView(start)
        content.addView(SettingRow.divider(context))
        content.addView(end)
    }

    private fun buildOtherToggles() {
        content.addView(SectionHeader.create(context, "Speed up"))
        val speed = toggleWith(object : ToggleAction {
            override fun onCheckedChanged(checked: Boolean) {
                val current = events
                if (current != null) current.onSpeedUpOnlyChanged(checked)
            }
        })
        speedUpOnly = ToggleSlot(speed)
        content.addView(
            RowView(
                context,
                "Speed up only",
                "A hold on the like or comment button speeds the video up without liking it or "
                    + "opening its comments. A tap still does both.",
                speed,
            ),
        )

        content.addView(SectionHeader.create(context, "Pause"))
        val pause = toggleWith(object : ToggleAction {
            override fun onCheckedChanged(checked: Boolean) {
                val current = events
                if (current != null) current.onPauseImageSearchChanged(checked)
            }
        })
        pauseImageSearch = ToggleSlot(pause)
        content.addView(
            RowView(
                context,
                "Disable image search on pause",
                "Hide the image-search entries while a video is paused. Off restores TikTok's entries.",
                pause,
            ),
        )

        content.addView(SectionHeader.create(context, "Search"))
        val hidden = toggleWith(object : ToggleAction {
            override fun onCheckedChanged(checked: Boolean) {
                val current = events
                if (current != null) current.onFeedSearchChanged(checked)
            }
        })
        feedSearch = ToggleSlot(hidden)
        content.addView(
            RowView(
                context,
                "Hide feed search suggestion",
                "Hide the Search \u00b7 <query> bar TikTok adds under a video in the feed. "
                    + "Off restores it.",
                hidden,
            ),
        )
    }

    override fun render(state: FeedUiState) {
        val master = handleMaster
        if (master != null) master.bind(state.handleEnabled)
        val copy = copyOnHold
        if (copy != null) copy.bind(state.copyOnHold)
        val feedSurfaceToggle = feedSurface
        if (feedSurfaceToggle != null) feedSurfaceToggle.bind(state.feedSurface)
        val feedSurfaceRowSlot = feedSurfaceRow
        if (feedSurfaceRowSlot != null) feedSurfaceRowSlot.bind(state.handleEnabled)
        val commentsSurfaceToggle = commentsSurface
        if (commentsSurfaceToggle != null) commentsSurfaceToggle.bind(state.commentsSurface)
        val commentsSurfaceRowSlot = commentsSurfaceRow
        if (commentsSurfaceRowSlot != null) commentsSurfaceRowSlot.bind(state.handleEnabled)

        val post = postTime
        if (post != null) post.bind(state.postTimeEnabled)
        val compact = compactTime
        if (compact != null) compact.bind(state.compactTime)
        val compactRowSlot = compactRow
        if (compactRowSlot != null) compactRowSlot.bind(state.postTimeEnabled)
        val dateRowSlot = dateRow
        if (dateRowSlot != null) dateRowSlot.bind(state.postTimeEnabled)
        val patternRowSlot = patternRow
        if (patternRowSlot != null) patternRowSlot.bind(state.postTimeEnabled)
        val patternSlot = patternVisibility
        if (patternSlot != null) patternSlot.bind(state.customPattern)
        val date = dateAction
        if (date != null && (!hasBoundDateFormat || boundDateFormatIndex != state.dateFormatIndex)) {
            val labels = PostDateFormat.labels()
            if (state.dateFormatIndex >= 0 && state.dateFormatIndex < labels.size) {
                date.setText(labels[state.dateFormatIndex])
            }
            boundDateFormatIndex = state.dateFormatIndex
            hasBoundDateFormat = true
        }
        val clock = clockTime
        if (clock != null) clock.bind(state.clockEnabled)
        val clockRowSlot = clockRow
        if (clockRowSlot != null) clockRowSlot.bind(state.postTimeEnabled)

        val ads = adsFiltered
        if (ads != null) ads.bind(state.adsFiltered)
        val survey = surveyFiltered
        if (survey != null) survey.bind(state.surveyFiltered)
        val live = liveFiltered
        if (live != null) live.bind(state.liveFiltered)
        val drama = dramaFiltered
        if (drama != null) drama.bind(state.dramaFiltered)
        val shop = shopFiltered
        if (shop != null) shop.bind(state.shopFiltered)

        val seek = seekBar
        if (seek != null) seek.bind(state.seekBarAlwaysOn)
        val zoom = zoomOut
        if (zoom != null) zoom.bind(state.zoomOutEnabled)
        val scaleRow = zoomScaleRow
        if (scaleRow != null) scaleRow.bind(state.zoomOutEnabled)
        val positionRow = zoomPositionRow
        if (positionRow != null) positionRow.bind(state.zoomOutEnabled)

        val resumeToggle = resume
        if (resumeToggle != null) resumeToggle.bind(state.resumeEnabled)
        val startRow = resumeStartRow
        if (startRow != null) startRow.bind(state.resumeEnabled)
        val endRow = resumeEndRow
        if (endRow != null) endRow.bind(state.resumeEnabled)

        val speed = speedUpOnly
        if (speed != null) speed.bind(state.speedUpOnly)
        val pause = pauseImageSearch
        if (pause != null) pause.bind(state.pauseImageSearchDisabled)
        val search = feedSearch
        if (search != null) search.bind(state.feedSearchHidden)
    }
}
