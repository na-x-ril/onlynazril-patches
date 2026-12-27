@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.flags

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.TextView

import java.util.Collections

import app.onlynazril.extension.tiktok.ui.ChevronView
import app.onlynazril.extension.tiktok.ui.Fonts
import app.onlynazril.extension.tiktok.ui.RowView
import app.onlynazril.extension.tiktok.ui.Tokens
private const val STATE_LOADING = 0
private const val STATE_CONTENT = 1
private const val STATE_EMPTY = 2

private const val ROW_OVERRIDABLE = 0
private const val ROW_OBJECT = 1
private const val ROW_NOTE = 2


private class FlagRowHolder(
    val row: RowView,
    overridable: Boolean,
    val listener: FlagRowListener,
) : View.OnClickListener {
    private var entry: FlagEntry? = null

    init {
        if (overridable) row.setOnClickListener(this)
    }

    fun bind(item: FlagEntry) {
        entry = item
        row.bind(item.key, item.summary())
    }

    override fun onClick(view: View?) {
        val item = entry
        if (item != null) listener.onFlagClicked(item)
    }
}

internal interface FlagRowListener {
    fun onFlagClicked(entry: FlagEntry)
}

internal class FlagListAdapter(
    private val context: Context,
    private val listener: FlagRowListener,
) : BaseAdapter() {
    private var state = STATE_LOADING
    private var items: List<FlagEntry> = Collections.emptyList()
    private var stateText = "Loading flags..."

    fun showLoading() {
        if (state == STATE_LOADING) return
        state = STATE_LOADING
        stateText = "Loading flags..."
        items = Collections.emptyList()
        notifyDataSetChanged()
    }

    fun showMatches(matches: List<FlagEntry>) {
        if (state == STATE_CONTENT && items === matches) return
        state = STATE_CONTENT
        items = matches
        notifyDataSetChanged()
    }

    fun showEmpty(text: String) {
        state = STATE_EMPTY
        stateText = text
        items = Collections.emptyList()
        notifyDataSetChanged()
    }

    override fun getCount(): Int {
        return if (state == STATE_CONTENT) items.size else 1
    }

    override fun getItem(position: Int): Any? {
        if (state != STATE_CONTENT) return null
        return items.get(position)
    }

    override fun getItemId(position: Int): Long {
        return if (state == STATE_CONTENT) position.toLong() else -1L
    }

    override fun getViewTypeCount(): Int = 3

    override fun getItemViewType(position: Int): Int {
        if (state != STATE_CONTENT) return ROW_NOTE
        val entry = items.get(position)
        return if ("o".equals(entry.type)) ROW_OBJECT else ROW_OVERRIDABLE
    }

    override fun hasStableIds(): Boolean = false

    override fun areAllItemsEnabled(): Boolean = false

    override fun isEnabled(position: Int): Boolean {
        if (state != STATE_CONTENT) return false
        val entry = items.get(position)
        return !"o".equals(entry.type)
    }

    override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
        val viewType = getItemViewType(position)
        if (viewType == ROW_NOTE) {
            val note: TextView
            if (convertView is TextView) {
                note = convertView
            } else {
                note = flagListNote(context)
            }
            note.setText(stateText)
            return note
        }
        val row: RowView
        val holder: FlagRowHolder
        if (convertView is RowView) {
            row = convertView
            val existing = row.getTag()
            if (existing is FlagRowHolder) {
                holder = existing
            } else {
                val overridable = viewType == ROW_OVERRIDABLE
                holder = FlagRowHolder(row, overridable, listener)
                row.setTag(holder)
            }
        } else {
            val overridable = viewType == ROW_OVERRIDABLE
            val trailing = if (overridable) ChevronView(context) else null
            row = RowView(context, " ", " ", trailing)
            row.capTitleWidth(0.62f)
            holder = FlagRowHolder(row, overridable, listener)
            row.setTag(holder)
        }
        holder.bind(items.get(position))
        return row
    }
}

internal fun flagListNote(context: Context): TextView {
    val view = TextView(context)
    view.setTextSize(Tokens.SUBTITLE_SP)
    view.setTextColor(Tokens.TEXT_SECONDARY)
    view.setTypeface(Fonts.face(false))
    view.setPadding(
        Tokens.dp(context, Tokens.SPACE_4),
        Tokens.dp(context, Tokens.SPACE_3),
        Tokens.dp(context, Tokens.SPACE_4),
        Tokens.dp(context, Tokens.SPACE_3),
    )
    return view
}
