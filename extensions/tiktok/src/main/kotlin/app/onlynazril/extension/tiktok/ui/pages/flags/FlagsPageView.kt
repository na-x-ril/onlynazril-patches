package app.onlynazril.extension.tiktok.ui.pages.flags

import android.content.Context
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

import app.onlynazril.extension.tiktok.ui.components.ActionView
import app.onlynazril.extension.tiktok.ui.components.PageHeader
import app.onlynazril.extension.tiktok.ui.components.PillChip
import app.onlynazril.extension.tiktok.ui.components.StateRow
import app.onlynazril.extension.tiktok.ui.components.TextField
import app.onlynazril.extension.tiktok.ui.dialogs.Prompt
import app.onlynazril.extension.tiktok.ui.pages.support.StateSink
import app.onlynazril.extension.tiktok.ui.support.configureList
import app.onlynazril.extension.tiktok.ui.support.horizontalLayout
import app.onlynazril.extension.tiktok.ui.support.linearParams
import app.onlynazril.extension.tiktok.ui.support.onTextChanged
import app.onlynazril.extension.tiktok.ui.support.restorePendingListScroll
import app.onlynazril.extension.tiktok.ui.support.setPaddingDp
import app.onlynazril.extension.tiktok.ui.theme.Tokens
import app.onlynazril.extension.tiktok.ui.theme.dp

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
        header.setPaddingDp(0, 0, 0, Tokens.SPACE_1)
        val built = buildHeader()
        count = built.count
        resetRow = built.resetRow
        list.configureList(context, adapter)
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
        header.addView(
            searchField,
            context.linearParams(
                height = context.dp(44),
                leftDp = Tokens.SPACE_4,
                topDp = Tokens.SPACE_1,
                rightDp = Tokens.SPACE_4,
                bottomDp = Tokens.SPACE_1,
            ),
        )

        val countView = StateRow.create(context, "Loading flags...")
        countView.setTextSize(Tokens.ROW_SUMMARY_SP)
        countView.setPaddingDp(Tokens.SPACE_4, Tokens.SPACE_1)
        countView.visibility = View.VISIBLE
        header.addView(countView)

        header.addView(buildChips())

        searchField.onTextChanged { query ->
            listener.onFlagQueryChanged(query)
        }
        return HeaderParts(countView, reset)
    }

    private fun buildResetRow(): View {
        val row = context.horizontalLayout(Gravity.END)
        row.setPaddingDp(Tokens.SPACE_4, Tokens.SPACE_1)
        row.addView(
            ActionView(
                context,
                "Reset all overrides",
                {
                    Prompt.show(
                        context,
                        "Reset overrides",
                        "Every override is cleared and TikTok's own values return.",
                        "Reset",
                        { listener.onResetOverridesConfirmed() },
                    )
                },
            ),
        )
        // Keep the slot in the header even while hidden: loading and reset both change the
        // override count, and removing the row would move the search field and list under it.
        row.visibility = View.INVISIBLE
        return row
    }

    private fun buildChips(): View {
        val scroller = HorizontalScrollView(context)
        scroller.isHorizontalScrollBarEnabled = false
        val row = context.horizontalLayout()
        row.setPaddingDp(Tokens.SPACE_4, Tokens.SPACE_1)
        var chipIndex = 0
        while (chipIndex < CHIP_TYPES.size) {
            val type = CHIP_TYPES[chipIndex]
            val label = CHIP_LABELS[chipIndex]
            chipIndex++
            val view = PillChip.create(
                context,
                label,
                { listener.onFlagTypeSelected(type) },
            )
            chips.add(view)
            row.addView(view, PillChip.rowParams(context))
        }
        scroller.addView(row)
        return scroller
    }

    private fun paintChips(type: String) {
        val previous = paintedType
        if (previous != null && previous == type) return
        paintedType = type
        var index = 0
        while (index < chips.size) {
            paintChip(chips.get(index), CHIP_TYPES[index] == type)
            index++
        }
    }

    private fun paintChip(chip: ActionView, selected: Boolean) {
        chip.setPillSelected(selected)
    }

    override fun render(state: FlagsUiState) {
        val resetVisible = state.overrideCount > 0
        if (!hasBoundReset || boundResetVisible != resetVisible) {
            resetRow.visibility = if (resetVisible) View.VISIBLE else View.INVISIBLE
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
        if (previous != null && previous == text) return
        boundCountText = text
        count.text = text
        count.visibility = View.VISIBLE
    }

    private fun updateCount(total: Int) {
        val text = "$total flag${if (total == 1) "" else "s"}."
        setCountText(text)
    }

    override fun onFlagClicked(entry: FlagEntry) {
        listener.onFlagClicked(entry)
    }
}
