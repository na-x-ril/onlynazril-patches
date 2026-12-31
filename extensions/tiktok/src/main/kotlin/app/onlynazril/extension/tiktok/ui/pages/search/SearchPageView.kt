package app.onlynazril.extension.tiktok.ui.pages.search

import android.content.Context
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView

import app.onlynazril.extension.tiktok.ui.components.PageHeader
import app.onlynazril.extension.tiktok.ui.components.TextField
import app.onlynazril.extension.tiktok.ui.pages.support.StateSink
import app.onlynazril.extension.tiktok.ui.support.configureList
import app.onlynazril.extension.tiktok.ui.support.linearParams
import app.onlynazril.extension.tiktok.ui.support.onTextChanged
import app.onlynazril.extension.tiktok.ui.support.restorePendingListScroll
import app.onlynazril.extension.tiktok.ui.support.setPaddingDp
import app.onlynazril.extension.tiktok.ui.theme.Tokens
import app.onlynazril.extension.tiktok.ui.theme.dp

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
        list.configureList(context, adapter)
    }

    private fun buildHeader(
        header: LinearLayout,
        queryListener: SearchQueryListener,
    ): EditText {
        header.setPaddingDp(0, 0, 0, Tokens.SPACE_1)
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
        header.addView(
            field,
            context.linearParams(
                height = context.dp(44),
                leftDp = Tokens.SPACE_4,
                topDp = Tokens.SPACE_2,
                rightDp = Tokens.SPACE_4,
                bottomDp = Tokens.SPACE_1,
            ),
        )
        field.onTextChanged { query ->
            queryListener.onQueryChanged(query)
        }
        return field
    }

    fun focusField() {
        searchField.post {
            searchField.requestFocus()
            val keyboard = context.getSystemService(Context.INPUT_METHOD_SERVICE)
                as? InputMethodManager
            keyboard?.showSoftInput(searchField, 0)
        }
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
        val queryChanged = previousQuery == null || previousQuery != state.query
        renderedQuery = state.query
        if (!restored && queryChanged) list.setSelection(0)
    }
}
