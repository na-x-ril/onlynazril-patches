@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.search

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.InsetDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.AbsListView
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView

import app.onlynazril.extension.tiktok.ui.components.PageHeader
import app.onlynazril.extension.tiktok.ui.components.TextField
import app.onlynazril.extension.tiktok.ui.pages.support.StateSink
import app.onlynazril.extension.tiktok.ui.support.restorePendingListScroll
import app.onlynazril.extension.tiktok.ui.theme.Tokens

/**
 * Renders [SearchUiState] into the fixed header and recycled result list. It forwards queries
 * and result clicks; the controller owns index/search work and the shell owns navigation.
 */
internal class SearchPageView(
    private val context: Context,
    header: LinearLayout,
    private val list: ListView,
    queryListener: SearchQueryListener,
    resultListener: SearchResultListener,
) : StateSink<SearchUiState> {
    private val adapter = SearchListAdapter(context, resultListener)
    private val searchField: EditText = buildHeader(header, queryListener)
    private var renderedQuery: String? = null

    init {
        configureList()
    }

    private fun buildHeader(
        header: LinearLayout,
        queryListener: SearchQueryListener,
    ): EditText {
        header.setPadding(0, 0, 0, Tokens.dp(context, Tokens.SPACE_1))
        header.addView(
            PageHeader.create(
                context,
                "Find a row by its name or what it does. Tap or hold a row to open its group.",
            ),
        )
        val field = TextField.create(context)
            .hint("Search settings")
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
            Tokens.dp(context, Tokens.SPACE_2),
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_1),
        )
        header.addView(field, fieldParams)
        field.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                queryListener.onQueryChanged(if (s == null) "" else s.toString())
            }
        })
        return field
    }

    private fun configureList() {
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

    fun focusField() {
        searchField.post(object : Runnable {
            override fun run() {
                searchField.requestFocus()
                val keyboard = context.getSystemService(Context.INPUT_METHOD_SERVICE)
                    as? InputMethodManager
                if (keyboard != null) keyboard.showSoftInput(searchField, 0)
            }
        })
    }

    /** Consumes a pending list scroll saved before the search page was covered. */
    fun restoreScroll() {
        restorePendingListScroll(list)
    }

    override fun render(state: SearchUiState) {
        if (state.phase != SEARCH_PHASE_RESULTS) {
            renderedQuery = null
            adapter.showNote(state.phase, state.message)
            return
        }
        adapter.showResults(state.results)
        val restored = restorePendingListScroll(list)
        val previousQuery = renderedQuery
        val queryChanged = previousQuery == null || !previousQuery.equals(state.query)
        renderedQuery = state.query
        if (!restored && queryChanged) list.setSelection(0)
    }
}
