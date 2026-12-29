@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.search

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.TextView

import java.util.Collections

import app.onlynazril.extension.tiktok.ui.components.ChevronView
import app.onlynazril.extension.tiktok.ui.components.RowView
import app.onlynazril.extension.tiktok.ui.components.StateRow

private const val ROW_RESULT = 0
private const val ROW_NOTE = 1

internal interface SearchResultListener {
    fun onSearchResultClicked(entry: SearchEntry)
}

private class SearchRowHolder(
    val row: RowView,
    private val listener: SearchResultListener,
) : View.OnClickListener, View.OnLongClickListener {
    private var entry: SearchEntry? = null

    init {
        row.setOnClickListener(this)
        row.setOnLongClickListener(this)
    }

    fun bind(item: SearchEntry) {
        entry = item
        row.bind(item.title, item.summary)
    }

    override fun onClick(view: View?) {
        openEntry()
    }

    override fun onLongClick(view: View?): Boolean {
        openEntry()
        return true
    }

    private fun openEntry() {
        val current = entry
        if (current != null) listener.onSearchResultClicked(current)
    }
}

internal class SearchListAdapter(
    private val context: Context,
    private val listener: SearchResultListener,
) : BaseAdapter() {
    private var phase = SEARCH_PHASE_IDLE
    private var items: List<SearchEntry> = Collections.emptyList<SearchEntry>()
    private var message = ""

    fun showResults(results: List<SearchEntry>) {
        if (phase == SEARCH_PHASE_RESULTS && items === results) return
        phase = SEARCH_PHASE_RESULTS
        items = results
        message = ""
        notifyDataSetChanged()
    }

    fun showNote(nextPhase: Int, nextMessage: String) {
        if (phase == nextPhase && items.isEmpty() && sameText(message, nextMessage)) return
        phase = nextPhase
        items = Collections.emptyList<SearchEntry>()
        message = nextMessage
        notifyDataSetChanged()
    }

    override fun getCount(): Int {
        return if (phase == SEARCH_PHASE_RESULTS) items.size else 1
    }

    override fun getItem(position: Int): Any? {
        if (phase != SEARCH_PHASE_RESULTS) return null
        return items.get(position)
    }

    override fun getItemId(position: Int): Long {
        if (phase != SEARCH_PHASE_RESULTS) return -1L
        return items.get(position).id
    }

    override fun hasStableIds(): Boolean = true

    override fun getViewTypeCount(): Int = 2

    override fun getItemViewType(position: Int): Int {
        return if (phase == SEARCH_PHASE_RESULTS) ROW_RESULT else ROW_NOTE
    }

    override fun areAllItemsEnabled(): Boolean = false

    override fun isEnabled(position: Int): Boolean {
        return phase == SEARCH_PHASE_RESULTS
    }

    override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
        val viewType = getItemViewType(position)
        if (viewType == ROW_NOTE) {
            val note: TextView
            if (convertView is TextView) {
                note = convertView
            } else {
                note = StateRow.create(context, message)
            }
            note.setText(message)
            return note
        }
        val row: RowView
        val holder: SearchRowHolder
        if (convertView is RowView) {
            row = convertView
            val existing = row.getTag()
            if (existing is SearchRowHolder) {
                holder = existing
            } else {
                holder = SearchRowHolder(row, listener)
                row.setTag(holder)
            }
        } else {
            row = RowView(context, " ", " ", ChevronView(context))
            row.capTitleWidth(0.78f)
            holder = SearchRowHolder(row, listener)
            row.setTag(holder)
        }
        holder.bind(items.get(position))
        return row
    }
}

private fun sameText(first: String, second: String): Boolean {
    return first.equals(second)
}
