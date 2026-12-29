@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.feed

/** Immutable snapshot the Feed page renders; the controller owns all transitions. */
internal class FeedUiState(
    val handleEnabled: Boolean,
    val copyOnHold: Boolean,
    val feedSurface: Boolean,
    val commentsSurface: Boolean,
    val regionMode: Int,
    val postTimeEnabled: Boolean,
    val compactTime: Boolean,
    val dateFormatIndex: Int,
    val customPattern: Boolean,
    val clockEnabled: Boolean,
    val adsFiltered: Boolean,
    val surveyFiltered: Boolean,
    val liveFiltered: Boolean,
    val dramaFiltered: Boolean,
    val shopFiltered: Boolean,
    val viewsMin: Long,
    val viewsMax: Long,
    val likesMin: Long,
    val likesMax: Long,
    val seekBarAlwaysOn: Boolean,
    val zoomOutEnabled: Boolean,
    val zoomScalePercent: Int,
    val zoomScaleMin: Long,
    val zoomScaleMax: Long,
    val zoomPositionIndex: Int,
    val resumeEnabled: Boolean,
    val resumeStartSeconds: Int,
    val resumeEndSeconds: Int,
    val speedUpOnly: Boolean,
    val pauseImageSearchDisabled: Boolean,
    val feedSearchHidden: Boolean,
)
