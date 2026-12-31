package app.onlynazril.extension.tiktok.ui.support

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.InsetDrawable
import android.view.Gravity
import android.view.View
import android.widget.AbsListView
import android.widget.BaseAdapter
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView

import app.onlynazril.extension.tiktok.ui.theme.Fonts
import app.onlynazril.extension.tiktok.ui.theme.Tokens
import app.onlynazril.extension.tiktok.ui.theme.dp

import kotlin.math.max

internal fun Context.textView(
    text: CharSequence? = null,
    sizeSp: Float = Tokens.ACTION_SP,
    color: Int = Tokens.TEXT_PRIMARY,
    bold: Boolean = false,
    gravity: Int = Gravity.START,
): TextView {
    return TextView(this).apply {
        this.text = text
        setTextSize(sizeSp)
        setTextColor(color)
        setTypeface(Fonts.face(bold))
        this.gravity = gravity
    }
}

internal fun Context.verticalLayout(gravity: Int = Gravity.START): LinearLayout {
    return LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        this.gravity = gravity
    }
}

internal fun Context.horizontalLayout(gravity: Int = Gravity.START): LinearLayout {
    return LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        this.gravity = gravity
    }
}

internal fun Context.linearParams(
    width: Int = LinearLayout.LayoutParams.MATCH_PARENT,
    height: Int = LinearLayout.LayoutParams.WRAP_CONTENT,
    weight: Float = 0f,
    leftDp: Int = 0,
    topDp: Int = 0,
    rightDp: Int = 0,
    bottomDp: Int = 0,
): LinearLayout.LayoutParams {
    return LinearLayout.LayoutParams(width, height, weight).apply {
        leftMargin = dp(leftDp)
        topMargin = dp(topDp)
        rightMargin = dp(rightDp)
        bottomMargin = dp(bottomDp)
    }
}

internal fun Context.iconButton(
    description: String,
    onClick: () -> Unit,
    iconGravity: Int = Gravity.CENTER,
    icon: () -> View,
): FrameLayout {
    val button = FrameLayout(this)
    button.isClickable = true
    button.isFocusable = true
    button.contentDescription = description
    button.onClick(onClick)
    val iconSize = dp(Tokens.SPACE_6)
    val iconParams = FrameLayout.LayoutParams(iconSize, iconSize)
    iconParams.gravity = iconGravity
    button.addView(icon(), iconParams)
    return button
}

internal fun Context.iconButtonParams(): LinearLayout.LayoutParams {
    val targetSize = dp(Tokens.SPACE_12)
    return LinearLayout.LayoutParams(targetSize, targetSize)
}

internal fun ListView.configureList(context: Context, adapter: BaseAdapter) {
    divider = InsetDrawable(
        ColorDrawable(Tokens.HAIRLINE),
        context.dp(Tokens.SPACE_4),
        0,
        context.dp(Tokens.SPACE_4),
        0,
    )
    dividerHeight = max(1, context.dp(0.5f))
    selector = ColorDrawable(Color.TRANSPARENT)
    setBackgroundColor(Tokens.BACKGROUND)
    isVerticalScrollBarEnabled = false
    val listFooter = View(context)
    listFooter.layoutParams = AbsListView.LayoutParams(
        AbsListView.LayoutParams.MATCH_PARENT,
        context.dp(Tokens.SPACE_8),
    )
    addFooterView(listFooter, null, false)
    this.adapter = adapter
}
