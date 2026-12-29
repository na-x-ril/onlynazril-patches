@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.flags

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.InsetDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.AbsListView
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

import java.util.ArrayList

import app.onlynazril.extension.tiktok.ui.components.ActionView
import app.onlynazril.extension.tiktok.ui.components.PageHeader
import app.onlynazril.extension.tiktok.ui.components.PillChip
import app.onlynazril.extension.tiktok.ui.components.StateRow
import app.onlynazril.extension.tiktok.ui.components.TextField
import app.onlynazril.extension.tiktok.ui.dialogs.Prompt
import app.onlynazril.extension.tiktok.ui.pages.support.StateSink
import app.onlynazril.extension.tiktok.ui.support.restorePendingListScroll
import app.onlynazril.extension.tiktok.ui.theme.Tokens
private val CHIP_TYPES = arrayOf("", "b", "i", "j", "f", "d", "s", "o")
private val CHIP_LABELS = arrayOf("All", "Boolean", "Int", "Long", "Float", "Double", "String", "Object")

internal interface FlagsViewListener {
    fun onFlagQueryChanged(query: String)
    fun onFlagTypeSelected(type: String)
    fun onFlagClicked(entry: FlagEntry)
    fun onResetOverridesConfirmed()
}

private class HeaderParts(
    val count: TextView,
    val resetRow: View,
)

/** Renders a [FlagsUiState] into the header and recycled list; it never runs search or storage. */
internal class FlagsPageView(
    private val context: Context,
    private val header: LinearLayout,
    private val list: ListView,
    private val listener: FlagsViewListener,
) : StateSink<FlagsUiState>, FlagRowListener {
    private val adapter = FlagListAdapter(context, this)
    private val chips = ArrayList<ActionView>()
    private val count: TextView
    private val resetRow: View
    private var paintedType: String? = null
    private var boundResetVisible = false
    private var hasBoundReset = false
    private var boundCountText: String? = null

    init {
        header.setPadding(0, 0, 0, Tokens.dp(context, Tokens.SPACE_1))
        val built = buildHeader()
        count = built.count
        resetRow = built.resetRow
        configureList(list)
    }

    private fun buildHeader(): HeaderParts {
        header.addView(
            PageHeader.create(
                context,
                "Flags TikTok has asked for. Tap one to override it; Reset hands it back. "
                    + "A flag read once at startup needs a restart.",
            ),
        )

        val reset = buildResetRow()
        header.addView(reset)

        val searchField = TextField.create(context)
            .hint("Search flags")
            .imeOptions(EditorInfo.IME_ACTION_SEARCH)
            .horizontalPaddingDp(Tokens.SPACE_4)
            .alignStart()
            .build()
        val fieldParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            Tokens.dp(context, 44),
        )
        fieldParams.setMargins(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_1),
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_1),
        )
        header.addView(searchField, fieldParams)

        val countView = StateRow.create(context, "Loading flags...")
        countView.setTextSize(Tokens.ROW_SUMMARY_SP)
        countView.setPadding(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_1),
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_1),
        )
        countView.setVisibility(View.VISIBLE)
        header.addView(countView)

        header.addView(buildChips())

        searchField.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                listener.onFlagQueryChanged(if (s == null) "" else s.toString())
            }
        })
        return HeaderParts(countView, reset)
    }

    private fun buildResetRow(): View {
        val row = LinearLayout(context)
        row.setOrientation(LinearLayout.HORIZONTAL)
        row.setGravity(Gravity.END)
        row.setPadding(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_1),
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_1),
        )
        row.addView(
            ActionView(
                context,
                "Reset all overrides",
                object : Runnable {
                    override fun run() {
                        Prompt.show(
                            context,
                            "Reset overrides",
                            "Every override is cleared and TikTok's own values return.",
                            "Reset",
                            object : Runnable {
                                override fun run() {
                                    listener.onResetOverridesConfirmed()
                                }
                            },
                        )
                    }
                },
                true,
            ),
        )
        return row
    }

    private fun buildChips(): View {
        val scroller = HorizontalScrollView(context)
        scroller.setHorizontalScrollBarEnabled(false)
        val row = LinearLayout(context)
        row.setOrientation(LinearLayout.HORIZONTAL)
        row.setPadding(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_1),
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_1),
        )
        var chipIndex = 0
        while (chipIndex < CHIP_TYPES.size) {
            val type = CHIP_TYPES[chipIndex]
            val label = CHIP_LABELS[chipIndex]
            chipIndex++
            val view = PillChip.create(
                context,
                label,
                object : Runnable {
                    override fun run() {
                        listener.onFlagTypeSelected(type)
                    }
                },
            )
            chips.add(view)
            row.addView(view, PillChip.rowParams(context))
        }
        scroller.addView(row)
        return scroller
    }

    private fun paintChips(type: String) {
        val previous = paintedType
        if (previous != null && previous.equals(type)) return
        paintedType = type
        var index = 0
        while (index < chips.size) {
            paintChip(chips.get(index), CHIP_TYPES[index].equals(type))
            index++
        }
    }

    private fun paintChip(chip: ActionView, selected: Boolean) {
        chip.setPillSelected(selected)
    }

    private fun configureList(list: ListView) {
        val divider = InsetDrawable(
            ColorDrawable(Tokens.HAIRLINE),
            Tokens.dp(context, Tokens.SPACE_4),
            0,
            Tokens.dp(context, Tokens.SPACE_4),
            0,
        )
        list.setDivider(divider)
        list.setDividerHeight(Math.max(1, Tokens.dp(context, 0.5f)))
        list.setSelector(ColorDrawable(Color.TRANSPARENT))
        list.setBackgroundColor(Tokens.BACKGROUND)
        list.setVerticalScrollBarEnabled(false)
        val footer = View(context)
        footer.setLayoutParams(
            AbsListView.LayoutParams(
                AbsListView.LayoutParams.MATCH_PARENT,
                Tokens.dp(context, Tokens.SPACE_8),
            ),
        )
        list.addFooterView(footer, null, false)
        list.setAdapter(adapter)
    }

    override fun render(state: FlagsUiState) {
        val resetVisible = state.overrideCount > 0
        if (!hasBoundReset || boundResetVisible != resetVisible) {
            resetRow.setVisibility(if (resetVisible) View.VISIBLE else View.GONE)
            boundResetVisible = resetVisible
            hasBoundReset = true
        }
        paintChips(state.type)
        if (state.phase == FLAGS_PHASE_LOADING) {
            setCountText("Loading flags...")
            adapter.showLoading()
            return
        }
        if (state.phase == FLAGS_PHASE_EMPTY) {
            updateCount(0)
            adapter.showEmpty(state.message)
            return
        }
        updateCount(state.total)
        adapter.showMatches(state.matches)
        restorePendingListScroll(list)
    }

    private fun setCountText(text: String) {
        val previous = boundCountText
        if (previous != null && previous.equals(text)) return
        boundCountText = text
        count.setText(text)
        count.setVisibility(View.VISIBLE)
    }

    private fun updateCount(total: Int) {
        val text = total.toString() + " flag" + (if (total == 1) "" else "s") + "."
        setCountText(text)
    }

    override fun onFlagClicked(entry: FlagEntry) {
        listener.onFlagClicked(entry)
    }
}
