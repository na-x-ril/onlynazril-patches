@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.content

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout

import java.util.ArrayDeque
import java.util.ArrayList

import app.onlynazril.extension.tiktok.ui.components.ActionView
import app.onlynazril.extension.tiktok.ui.components.RowView
import app.onlynazril.extension.tiktok.ui.components.SectionHeader
import app.onlynazril.extension.tiktok.ui.components.SettingRow
import app.onlynazril.extension.tiktok.ui.components.ToggleView
import app.onlynazril.extension.tiktok.ui.pages.support.RowEnabledSlot
import app.onlynazril.extension.tiktok.ui.pages.support.StateSink
import app.onlynazril.extension.tiktok.ui.pages.support.ToggleSlot
import app.onlynazril.extension.tiktok.ui.theme.Tokens

/** Renders [ContentUiState] into the Content & appearance rows; it never reads settings or runs actions. */
internal class ContentPageView(
    private val context: Context,
    private val content: LinearLayout,
) : StateSink<ContentUiState> {
    private var events: ContentEvents? = null
    private var commentCopy: ToggleSlot? = null
    private var commentTranslate: ToggleSlot? = null
    private var profileBackground: ToggleSlot? = null
    private var fontEnabled: ToggleSlot? = null
    private var importRow: RowEnabledSlot? = null
    private var fontList: LinearLayout? = null
    private var emptyFontRow: RowView? = null
    private var clearAllRow: View? = null
    private val activeFontRows = ArrayList<FontRow>()
    private val recycledFontRows = ArrayDeque<FontRow>()
    private var hasBoundFontEnabled = false
    private var boundFontEnabled = false
    private var hasBoundFontList = false
    private var boundFontNames: List<String>? = null
    private var boundSelectedFont: String? = null

    fun build(listener: ContentEvents) {
        if (events != null) return
        events = listener
        buildComments()
        buildProfileBackground()
        buildFont()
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

    private fun buildComments() {
        content.addView(SectionHeader.create(context, "Comments"))
        val copy = toggleWith(object : ToggleAction {
            override fun onCheckedChanged(checked: Boolean) {
                val current = events
                if (current != null) current.onCommentCopyChanged(checked)
            }
        })
        commentCopy = ToggleSlot(copy)
        content.addView(
            RowView(
                context,
                "Copy without username",
                "Copy a comment's own text and leave the username in front of it out.",
                copy,
            ),
        )
        content.addView(SettingRow.divider(context))
        val translate = toggleWith(object : ToggleAction {
            override fun onCheckedChanged(checked: Boolean) {
                val current = events
                if (current != null) current.onCommentTranslateChanged(checked)
            }
        })
        commentTranslate = ToggleSlot(translate)
        content.addView(
            RowView(
                context,
                "Always auto-translate comments",
                "Translate comments as they load with TikTok's own translator.",
                translate,
            ),
        )
    }

    private fun buildProfileBackground() {
        content.addView(SectionHeader.create(context, "Profile background"))
        val profile = toggleWith(object : ToggleAction {
            override fun onCheckedChanged(checked: Boolean) {
                val current = events
                if (current != null) current.onProfileBackgroundChanged(checked)
            }
        })
        profileBackground = ToggleSlot(profile)
        content.addView(
            RowView(
                context,
                "Profile background",
                "Set a static image or a video as the profile background, on "
                    + "accounts TikTok has not rolled it out to. You may not see it on your "
                    + "own profile; only other people do when they open it. Pick an image you "
                    + "are happy to publish, or choose one from your posts.",
                profile,
            ),
        )
    }

    private fun buildFont() {
        content.addView(SectionHeader.create(context, "Custom font"))
        val master = toggleWith(object : ToggleAction {
            override fun onCheckedChanged(checked: Boolean) {
                val current = events
                if (current != null) current.onFontEnabledChanged(checked)
            }
        })
        fontEnabled = ToggleSlot(master)
        content.addView(
            RowView(
                context,
                "Custom font",
                "Render TikTok's own text with an imported font file.",
                master,
            ),
        )

        content.addView(SettingRow.divider(context))
        val importRowView = RowView(
            context,
            "Import a font file",
            "Pick a .ttf or .otf. It is copied into the app's own files.",
            ActionView(
                context,
                "Pick",
                object : Runnable {
                    override fun run() {
                        val current = events
                        if (current != null) current.onPickFont()
                    }
                },
            ),
        )
        importRow = RowEnabledSlot(importRowView)
        content.addView(importRowView)

        val list = LinearLayout(context)
        list.setOrientation(LinearLayout.VERTICAL)
        fontList = list
        content.addView(list)

        val empty = RowView(
            context,
            "No font imported yet",
            "Pick a .ttf or .otf file to add one.",
            null,
        )
        empty.setRowEnabled(false)
        emptyFontRow = empty
        clearAllRow = buildClearAllRow()
    }

    private inner class FontRow {
        private var fontName: String = ""
        val row: RowView = buildRow()

        private fun buildRow(): RowView {
            val controls = LinearLayout(context)
            controls.setOrientation(LinearLayout.HORIZONTAL)
            controls.setGravity(Gravity.CENTER_VERTICAL)
            val fullRadius = Tokens.dp(context, 999).toFloat()
            val delete = ActionView(
                context,
                "Delete",
                Color.TRANSPARENT,
                Tokens.TEXT_DANGER,
                object : Runnable {
                    override fun run() {
                        val current = events
                        if (current != null) current.onDeleteFont(fontName)
                    }
                },
            )
            val deleteBg = GradientDrawable()
            deleteBg.setColor(Color.TRANSPARENT)
            deleteBg.setCornerRadius(fullRadius)
            deleteBg.setStroke(Tokens.dp(context, 1), Tokens.BORDER_DANGER)
            val deleteMask = GradientDrawable()
            deleteMask.setColor(Color.WHITE)
            deleteMask.setCornerRadius(fullRadius)
            delete.setBackground(
                RippleDrawable(ColorStateList.valueOf(Tokens.RIPPLE_ERROR), deleteBg, deleteMask),
            )
            controls.addView(
                delete,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ),
            )
            val built = RowView(context, "", null, controls)
            built.capTitleWidth(0.7f)
            built.setOnClickListener(object : View.OnClickListener {
                override fun onClick(view: View?) {
                    val current = events
                    if (current != null) current.onSelectFont(fontName)
                }
            })
            return built
        }

        fun bind(name: String, selected: String?, enabled: Boolean) {
            fontName = name
            row.bind(name, fontRowSummary(name, selected))
            row.setRowEnabled(enabled)
        }
    }

    private fun buildClearAllRow(): View {
        val row = LinearLayout(context)
        row.setOrientation(LinearLayout.HORIZONTAL)
        row.setGravity(Gravity.END)
        row.setPadding(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_1),
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_4),
        )
        row.addView(
            ActionView(
                context,
                "Clear all fonts",
                object : Runnable {
                    override fun run() {
                        val current = events
                        if (current != null) current.onClearFontsClicked()
                    }
                },
                true,
            ),
        )
        return row
    }

    private fun rebuildFontList(state: ContentUiState) {
        val list = fontList
        if (list == null) return
        list.removeAllViews()
        var recycleIndex = 0
        while (recycleIndex < activeFontRows.size) {
            recycledFontRows.addLast(activeFontRows.get(recycleIndex))
            recycleIndex++
        }
        activeFontRows.clear()
        if (state.fontNames.isEmpty()) {
            val empty = emptyFontRow
            if (empty != null) list.addView(empty)
            return
        }
        var index = 0
        while (index < state.fontNames.size) {
            val name = state.fontNames.get(index)
            index++
            val fontRow = obtainFontRow()
            fontRow.bind(name, state.selectedFont, state.fontEnabled)
            list.addView(SettingRow.divider(context))
            list.addView(fontRow.row)
            activeFontRows.add(fontRow)
        }
        val clear = clearAllRow
        if (clear != null) list.addView(clear)
    }

    private fun obtainFontRow(): FontRow {
        val reused = recycledFontRows.pollLast()
        if (reused != null) return reused
        return FontRow()
    }

    override fun render(state: ContentUiState) {
        val copy = commentCopy
        if (copy != null) copy.bind(state.commentCopy)
        val translate = commentTranslate
        if (translate != null) translate.bind(state.commentTranslate)
        val profile = profileBackground
        if (profile != null) profile.bind(state.profileBackground)
        val font = fontEnabled
        if (font != null) font.bind(state.fontEnabled)
        val importSlot = importRow
        if (importSlot != null) importSlot.bind(state.fontEnabled)

        if (!hasBoundFontEnabled || boundFontEnabled != state.fontEnabled) {
            boundFontEnabled = state.fontEnabled
            hasBoundFontEnabled = true
            var index = 0
            while (index < activeFontRows.size) {
                activeFontRows.get(index).row.setRowEnabled(state.fontEnabled)
                index++
            }
        }

        if (!hasBoundFontList ||
            !sameTextList(boundFontNames, state.fontNames) ||
            !sameText(boundSelectedFont, state.selectedFont)
        ) {
            hasBoundFontList = true
            boundFontNames = state.fontNames
            boundSelectedFont = state.selectedFont
            rebuildFontList(state)
        }
    }
}

private fun sameText(first: String?, second: String?): Boolean {
    if (first == null) return second == null
    if (second == null) return false
    return first.equals(second)
}

private fun sameTextList(first: List<String>?, second: List<String>): Boolean {
    if (first == null) return false
    if (first.size != second.size) return false
    var index = 0
    while (index < first.size) {
        if (!sameText(first.get(index), second.get(index))) return false
        index++
    }
    return true
}
