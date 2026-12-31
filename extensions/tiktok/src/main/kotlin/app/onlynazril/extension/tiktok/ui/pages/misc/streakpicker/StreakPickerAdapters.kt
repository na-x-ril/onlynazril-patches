package app.onlynazril.extension.tiktok.ui.pages.misc.streakpicker

import android.content.Context
import android.graphics.Outline
import android.graphics.drawable.Drawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

import app.onlynazril.extension.tiktok.streakrenew.StreakImageLoader
import app.onlynazril.extension.tiktok.ui.components.CHECK_SIZE_DP
import app.onlynazril.extension.tiktok.ui.components.CheckView
import app.onlynazril.extension.tiktok.ui.components.GroupAvatarDrawable
import app.onlynazril.extension.tiktok.ui.components.RowView
import app.onlynazril.extension.tiktok.ui.components.StateRow
import app.onlynazril.extension.tiktok.ui.pages.misc.STREAK_PICKER_CONTENT
import app.onlynazril.extension.tiktok.ui.pages.misc.StreakStickerEntry
import app.onlynazril.extension.tiktok.ui.pages.misc.StreakTargetEntry
import app.onlynazril.extension.tiktok.ui.pages.misc.streakTargetDetail
import app.onlynazril.extension.tiktok.ui.support.horizontalLayout
import app.onlynazril.extension.tiktok.ui.support.linearParams
import app.onlynazril.extension.tiktok.ui.support.setPaddingDp
import app.onlynazril.extension.tiktok.ui.support.textView
import app.onlynazril.extension.tiktok.ui.support.verticalLayout
import app.onlynazril.extension.tiktok.ui.theme.Tokens
import app.onlynazril.extension.tiktok.ui.theme.dp
import app.onlynazril.extension.tiktok.ui.theme.rippleShape

internal fun interface StreakTargetListener {
    fun onTargetClicked(conversationId: String)
}

internal fun interface StreakStickerListener {
    fun onStickerClicked(stickerId: String)
}

private const val ROW_TARGET = 0
private const val ROW_NOTE = 1

private const val AVATAR_SIZE_DP = 44
private const val STICKER_CELL_FALLBACK_DP = 96
private const val STICKER_CELL_RADIUS_DP = 12
private const val STICKER_IMAGE_RADIUS_DP = 8

/**
 * Recycled conversation rows for the streak picker.
 *
 * Row shape: avatar, then the shared title/summary column, then the check mark. The avatar is
 * the only non-RowView child; binding swaps its bitmap through [StreakImageLoader] and resets the
 * tag, so a recycled row never shows the previous conversation's photo.
 */
internal class StreakTargetAdapter(
    private val context: Context,
    private val listener: StreakTargetListener,
) : BaseAdapter() {
    private val avatarOutline = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            outline.setOval(0, 0, view.width, view.height)
        }
    }
    private var phase = -1
    private var items: List<StreakTargetEntry> = emptyList()
    private var checkedIds: Set<String> = emptySet()
    private var message = ""

    fun showContent(nextItems: List<StreakTargetEntry>, nextChecked: Set<String>) {
        if (phase == STREAK_PICKER_CONTENT && items === nextItems &&
            checkedIds == nextChecked
        ) {
            return
        }
        phase = STREAK_PICKER_CONTENT
        items = nextItems
        checkedIds = nextChecked
        message = ""
        notifyDataSetChanged()
    }

    fun showNote(nextPhase: Int, nextMessage: String) {
        if (phase == nextPhase && items.isEmpty() && message == nextMessage) return
        phase = nextPhase
        items = emptyList()
        checkedIds = emptySet()
        message = nextMessage
        notifyDataSetChanged()
    }

    override fun getCount(): Int =
        if (phase == STREAK_PICKER_CONTENT) items.size else 1

    override fun getItem(position: Int): Any? =
        if (phase == STREAK_PICKER_CONTENT) items[position] else null

    override fun getItemId(position: Int): Long =
        if (phase == STREAK_PICKER_CONTENT) {
            items[position].conversationId.hashCode().toLong()
        } else {
            -1L
        }

    override fun hasStableIds(): Boolean = true

    override fun getViewTypeCount(): Int = 2

    override fun getItemViewType(position: Int): Int =
        if (phase == STREAK_PICKER_CONTENT) ROW_TARGET else ROW_NOTE

    override fun areAllItemsEnabled(): Boolean = false

    override fun isEnabled(position: Int): Boolean = phase == STREAK_PICKER_CONTENT

    override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
        if (getItemViewType(position) == ROW_NOTE) {
            val note: TextView
            if (convertView is TextView) {
                note = convertView
            } else {
                note = StateRow.create(context, message)
            }
            note.text = message
            return note
        }
        val entry = items[position]
        val holder: TargetHolder
        val row: LinearLayout
        if (convertView is LinearLayout && convertView.tag is TargetHolder) {
            row = convertView
            holder = convertView.tag as TargetHolder
        } else {
            row = context.horizontalLayout(Gravity.CENTER_VERTICAL)
            row.setPaddingDp(Tokens.SPACE_3, Tokens.SPACE_2)
            row.setBackground(rowBackground(context, false))
            row.isClickable = true
            row.isFocusable = true

            val avatar = ImageView(context)
            avatar.scaleType = ImageView.ScaleType.CENTER_CROP
            avatar.outlineProvider = avatarOutline
            avatar.clipToOutline = true
            row.addView(
                avatar,
                LinearLayout.LayoutParams(
                    context.dp(AVATAR_SIZE_DP),
                    context.dp(AVATAR_SIZE_DP),
                ).apply { rightMargin = context.dp(Tokens.SPACE_3) },
            )

            val textColumn = context.verticalLayout()
            val title = context.textView(
                text = "",
                sizeSp = Tokens.ROW_TITLE_SP,
                bold = true,
            )
            val summary = context.textView(
                text = "",
                sizeSp = Tokens.ROW_SUMMARY_SP,
                color = Tokens.TEXT_SECONDARY,
            )
            textColumn.addView(title, context.linearParams())
            textColumn.addView(summary, context.linearParams(topDp = Tokens.SPACE_1))
            row.addView(textColumn, context.linearParams(width = 0, weight = 1f))

            val mark = CheckView(context)
            mark.visibility = View.INVISIBLE
            row.addView(
                mark,
                LinearLayout.LayoutParams(
                    context.dp(CHECK_SIZE_DP),
                    context.dp(CHECK_SIZE_DP),
                ).apply { leftMargin = context.dp(Tokens.SPACE_2) },
            )

            holder = TargetHolder(row, avatar, title, summary, mark, listener)
            row.tag = holder
        }
        holder.bind(entry, checkedIds.contains(entry.conversationId))
        return row
    }

    private class TargetHolder(
        private val row: LinearLayout,
        private val avatar: ImageView,
        private val title: TextView,
        private val summary: TextView,
        private val mark: CheckView,
        private val listener: StreakTargetListener,
    ) : View.OnClickListener {
        private var entry: StreakTargetEntry? = null
        private val groupAvatar = GroupAvatarDrawable()

        init {
            row.setOnClickListener(this)
        }

        fun bind(item: StreakTargetEntry, checked: Boolean) {
            entry = item
            title.text = item.displayName
            summary.text = streakTargetDetail(item)
            // The row sits on the panel itself, so unselected stays flat and only the selected
            // row lifts onto the choice surface with the brighter border.
            row.setBackground(rowBackground(row.context, checked))
            mark.visibility = if (checked) View.VISIBLE else View.INVISIBLE
            avatar.tag = null
            avatar.setImageDrawable(null)
            avatar.contentDescription = item.displayName
            if (!item.avatarUrl.isNullOrBlank()) {
                StreakImageLoader.loadInto(avatar, item.avatarUrl)
            } else if (item.isGroup) {
                avatar.setImageDrawable(groupAvatar)
            }
        }

        override fun onClick(view: View?) {
            val current = entry ?: return
            listener.onTargetClicked(current.conversationId)
        }
    }
}

/**
 * Recycled favorite-sticker cells for the picker grid (3 columns).
 *
 * The grid is a `GridView`; each recycled cell rebinds its image through [StreakImageLoader] and
 * clears the previous bitmap first, so a stale sticker never flashes on another cell.
 */
internal class StreakStickerGridAdapter(
    private val context: Context,
    private val listener: StreakStickerListener,
    private val columns: Int,
) : BaseAdapter() {
    private val cellOutline = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            outline.setRoundRect(
                0,
                0,
                view.width,
                view.height,
                context.dp(STICKER_CELL_RADIUS_DP).toFloat(),
            )
        }
    }
    private val imageOutline = object : ViewOutlineProvider() {
        override fun getOutline(view: View, outline: Outline) {
            outline.setRoundRect(
                0,
                0,
                view.width,
                view.height,
                context.dp(STICKER_IMAGE_RADIUS_DP).toFloat(),
            )
        }
    }
    private var phase = -1
    private var items: List<StreakStickerEntry> = emptyList()
    private var selectedId: String? = null
    private var message = ""

    fun showContent(nextItems: List<StreakStickerEntry>, nextSelectedId: String? = null) {
        if (phase == STREAK_PICKER_CONTENT && items === nextItems &&
            selectedId == nextSelectedId
        ) {
            return
        }
        phase = STREAK_PICKER_CONTENT
        items = nextItems
        selectedId = nextSelectedId
        message = ""
        notifyDataSetChanged()
    }

    fun showNote(nextPhase: Int, nextMessage: String) {
        if (phase == nextPhase && items.isEmpty() && message == nextMessage) return
        phase = nextPhase
        items = emptyList()
        message = nextMessage
        notifyDataSetChanged()
    }

    override fun getCount(): Int =
        if (phase == STREAK_PICKER_CONTENT) items.size else 1

    override fun getItem(position: Int): Any? =
        if (phase == STREAK_PICKER_CONTENT) items[position] else null

    override fun getItemId(position: Int): Long =
        if (phase == STREAK_PICKER_CONTENT) {
            items[position].stickerId.hashCode().toLong()
        } else {
            -1L
        }

    override fun hasStableIds(): Boolean = true

    override fun getViewTypeCount(): Int = 2

    override fun getItemViewType(position: Int): Int =
        if (phase == STREAK_PICKER_CONTENT) ROW_TARGET else ROW_NOTE

    override fun areAllItemsEnabled(): Boolean = false

    override fun isEnabled(position: Int): Boolean = phase == STREAK_PICKER_CONTENT

    override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
        if (getItemViewType(position) == ROW_NOTE) {
            val note: TextView
            if (convertView is TextView) {
                note = convertView
            } else {
                note = StateRow.create(context, message)
            }
            note.text = message
            return note
        }
        val entry = items[position]
        val holder: StickerHolder
        val cell: LinearLayout
        if (convertView is LinearLayout && convertView.tag is StickerHolder) {
            cell = convertView
            holder = convertView.tag as StickerHolder
        } else {
            cell = context.verticalLayout()
            cell.setPaddingDp(0, 0, 0, 0)
            cell.setBackground(stickerCellBackground(context, false))
            cell.outlineProvider = cellOutline
            cell.clipToOutline = true
            cell.isClickable = true
            cell.isFocusable = true

            val image = ImageView(context)
            // FIT_CENTER keeps the whole sticker visible; the square cell gives the image the
            // same width and height inside its inset, so no crop or letterbox strip appears.
            image.scaleType = ImageView.ScaleType.FIT_CENTER
            image.outlineProvider = imageOutline
            image.clipToOutline = true
            val imageParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            imageParams.setMargins(
                context.dp(Tokens.SPACE_1),
                context.dp(Tokens.SPACE_1),
                context.dp(Tokens.SPACE_1),
                context.dp(Tokens.SPACE_1),
            )
            cell.addView(image, imageParams)

            holder = StickerHolder(cell, image, listener)
            cell.tag = holder
        }
        resizeCell(cell, stickerCellSize(parent))
        holder.bind(entry, selectedId == entry.stickerId)
        return cell
    }

    /** Matches the cell height to the GridView column width so each sticker tile is square. */
    private fun stickerCellSize(parent: ViewGroup?): Int {
        val width = parent?.width ?: 0
        if (width <= 0) return context.dp(STICKER_CELL_FALLBACK_DP)
        val spacing = context.dp(Tokens.SPACE_2)
        val size = (width - spacing * (columns - 1)) / columns
        return if (size > 0) size else context.dp(STICKER_CELL_FALLBACK_DP)
    }

    private fun resizeCell(cell: View, size: Int) {
        val params = cell.layoutParams
        if (params == null) {
            cell.layoutParams = AbsListView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                size,
            )
            return
        }
        if (params.height == size) return
        params.height = size
        cell.layoutParams = params
    }

    private class StickerHolder(
        private val cell: LinearLayout,
        private val image: ImageView,
        private val listener: StreakStickerListener,
    ) : View.OnClickListener {
        init {
            cell.setOnClickListener(this)
        }

        private var entry: StreakStickerEntry? = null

        fun bind(item: StreakStickerEntry, selected: Boolean) {
            entry = item
            // No title or description in the grid: image only, with a brighter border
            // and a lifted surface on the currently picked sticker.
            cell.setBackground(stickerCellBackground(cell.context, selected))
            image.tag = null
            image.setImageBitmap(null)
            image.contentDescription = item.label
            if (!item.imageUrl.isNullOrBlank()) {
                StreakImageLoader.loadInto(image, item.imageUrl)
            }
        }

        override fun onClick(view: View?) {
            val current = entry ?: return
            listener.onStickerClicked(current.stickerId)
        }
    }
}

/**
 * Row background on the panel surface.
 *
 * Unselected rows carry the plain surface with a hairline border, so every target is visible as
 * its own row instead of melting into the panel. The selected row lifts onto the choice surface
 * with the brighter border, matching [ChoiceDialog]'s selected treatment. Ripple is the
 * standard pressed surface in both states.
 */
private fun rowBackground(context: Context, selected: Boolean): Drawable {
    return rippleShape(
        if (selected) Tokens.CHOICE_SELECTED else Tokens.SURFACE,
        context.dp(12).toFloat(),
        Tokens.SURFACE_PRESSED,
        context.dp(1),
        if (selected) Tokens.CHOICE_SELECTED_BORDER else Tokens.HAIRLINE,
    )
}

/**
 * Sticker cell background: rounded square, brighter border when this sticker is the picked one.
 */
private fun stickerCellBackground(
    context: Context,
    selected: Boolean,
): Drawable {
    return rippleShape(
        if (selected) Tokens.CHOICE_SELECTED else Tokens.SURFACE,
        context.dp(STICKER_CELL_RADIUS_DP).toFloat(),
        Tokens.SURFACE_PRESSED,
        context.dp(if (selected) 2 else 1),
        if (selected) Tokens.BG_WHITE else Tokens.HAIRLINE,
    )
}
