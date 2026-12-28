@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.dialogs

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.content.DialogInterface
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.util.Log
import android.view.Gravity
import android.view.Window
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

import app.onlynazril.extension.tiktok.internal.Activities
import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.ui.components.ActionView
import app.onlynazril.extension.tiktok.ui.theme.Fonts
import app.onlynazril.extension.tiktok.ui.theme.Tokens

/**
 * The one prompt the extension shows: a title, a message, and a confirm/dismiss pair.
 * <p>
 * Built from the screen's own palette instead of a dialog theme, because a theme brings its own
 * corner radius, panel colour and button chrome, and the app decides all three. The shape, the
 * palette and the control style therefore live here once, and every caller supplies only its copy
 * and what confirming does.
 * <p>
 * One at a time: a second request while a prompt is on screen is dropped rather than stacked, which
 * matters for the change prompt, where a run of switches can be flipped in a row.
 */
object Prompt {
    private const val TAG = "tiktokHandle"
    private const val CONFIRM = "Restart now"
    private const val DISMISS = "Got it"

    @Volatile
    private var showing = false

    private val NO_OP = object : Runnable {
        override fun run() {}
    }

    /**
     * A message with one way out and nothing to run: what the app bar's information mark opens.
     * <p>
     * The body is scrollable, because this is the one prompt whose text is longer than the panel:
     * a disclaimer that runs off the screen is worse than no disclaimer, and a fixed panel height
     * would clip it on a small window.
     */
    @JvmStatic
    fun inform(context: Context?, title: String?, message: String?) {
        try {
            if (showing) return
            val activity = Activities.of(context)
            if (activity == null || activity.isFinishing) return
            activity.runOnUiThread(object : Runnable {
                override fun run() {
                    display(activity, title, message, DISMISS, NO_OP, true)
                }
            })
        } catch (t: Throwable) {
            if (Debug.verbose()) Log.w(TAG, "prompt failed", t)
        }
    }

    /** Shows the prompt, or drops the request when one is already up. Nothing else is required. */
    @JvmStatic
    fun show(context: Context?, title: String?, message: String?, onConfirm: Runnable) {
        show(context, title, message, CONFIRM, onConfirm)
    }

    /**
     * Shows the prompt with the caller's own confirm label, for a prompt whose
     * confirm is not the restart the default label names.
     */
    @JvmStatic
    fun show(
        context: Context?,
        title: String?,
        message: String?,
        confirmLabel: String?,
        onConfirm: Runnable,
    ) {
        try {
            if (showing) return
            val activity = Activities.of(context)
            if (activity == null || activity.isFinishing) return
            activity.runOnUiThread(object : Runnable {
                override fun run() {
                    display(activity, title, message, confirmLabel, onConfirm, false)
                }
            })
        } catch (t: Throwable) {
            if (Debug.verbose()) Log.w(TAG, "prompt failed", t)
        }
    }

    private fun display(
        activity: Activity,
        title: String?,
        message: String?,
        confirmLabel: String?,
        onConfirm: Runnable,
        scrollable: Boolean,
    ) {
        try {
            val dialog = Dialog(activity)
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
            dialog.setContentView(
                panel(activity, dialog, title, message, confirmLabel, onConfirm, scrollable),
            )
            dialog.setOnDismissListener(object : DialogInterface.OnDismissListener {
                override fun onDismiss(dialog: DialogInterface?) {
                    showing = false
                }
            })

            val window = dialog.getWindow()
            if (window != null) {
                window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
                window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                val attributes = window.getAttributes()
                attributes.dimAmount = 0.6f
                window.setAttributes(attributes)
                // The one width every dialog uses, so a panel does not change size from one row to
                // the next.
                val width = Math.min(
                    Tokens.dp(activity, Tokens.PANEL_WIDTH_DP),
                    (activity.getResources().getDisplayMetrics().widthPixels
                        * Tokens.PANEL_WIDTH_FRACTION).toInt(),
                )
                window.setLayout(width, WindowManager.LayoutParams.WRAP_CONTENT)
            }
            showing = true
            dialog.show()
        } catch (t: Throwable) {
            if (Debug.verbose()) Log.w(TAG, "prompt failed", t)
        }
    }

    private fun panel(
        activity: Activity,
        dialog: Dialog,
        title: String?,
        message: String?,
        confirmLabel: String?,
        onConfirm: Runnable,
        scrollable: Boolean,
    ): LinearLayout {
        val column = LinearLayout(activity)
        column.setOrientation(LinearLayout.VERTICAL)
        column.setBackground(panelBackground(activity))
        // The panel's own inset, the same on all four sides. The bottom used to be smaller than the
        // other three, which made the button sit closer to the edge than the text did above it.
        column.setPadding(
            Tokens.dp(activity, Tokens.PANEL_PAD_DP),
            Tokens.dp(activity, Tokens.PANEL_PAD_DP),
            Tokens.dp(activity, Tokens.PANEL_PAD_DP),
            Tokens.dp(activity, Tokens.PANEL_PAD_DP),
        )

        // Title and message run the panel's full width and centre their text in it, so the content
        // reads as one centred block while the actions keep the bottom-right corner. Either may be
        // left out: a prompt that says everything in one line passes only a title.
        if (title != null && title.length > 0) {
            val heading = TextView(activity)
            heading.setText(title)
            heading.setTextSize(Tokens.PANEL_TITLE_SP)
            heading.setTypeface(Fonts.face(true))
            heading.setTextColor(Tokens.TEXT_PRIMARY)
            heading.setGravity(Gravity.CENTER)
            heading.setLineSpacing(Tokens.dp(activity, Tokens.SPACE_1).toFloat(), 1f)
            heading.setLayoutParams(
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ),
            )
            column.addView(heading)
        }

        if (message != null && message.length > 0) {
            val body = TextView(activity)
            body.setText(message)
            body.setTextSize(Tokens.SUBTITLE_SP)
            body.setTextColor(Tokens.TEXT_SECONDARY)
            body.setTypeface(Fonts.face(false))
            body.setGravity(Gravity.CENTER)
            body.setLineSpacing(Tokens.dp(activity, Tokens.SPACE_2).toFloat(), 1f)
            val bodyParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
            // The gap between the title and what follows it: the same measure as the panel's own
            // inset, so the dialog has one spacing and not a different one per edge.
            bodyParams.topMargin = if (title != null && title.length > 0) {
                Tokens.dp(activity, Tokens.SPACE_2)
            } else {
                0
            }
            bodyParams.bottomMargin = 0
            if (!scrollable) {
                body.setLayoutParams(bodyParams)
                column.addView(body)
            } else {
                // The text keeps its own height inside a scrolling frame, so the panel is never
                // taller than the window and a long disclaimer is reachable instead of clipped. The
                // frame is capped against the window through its layout height: given only
                // WRAP_CONTENT it grows to fit its text and then scrolls nothing, and the dialog
                // runs off the screen instead of scrolling.
                val frame = ScrollView(activity)
                frame.setFillViewport(false)
                val windowHeight = activity.getResources().getDisplayMetrics().heightPixels
                // Half the window, capped: the panel also carries its inset, a title and a button,
                // and the three together have to stay inside the window on a short one.
                bodyParams.height = Math.round(windowHeight * 0.45f)
                frame.setLayoutParams(bodyParams)
                frame.addView(body)
                column.addView(frame)
            }
        }

        // The action row sits a full step below the content, so the button reads as the panel's own
        // footer rather than as the last line of the message.
        val actions = LinearLayout(activity)
        actions.setOrientation(LinearLayout.HORIZONTAL)
        actions.setLayoutParams(
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )
        actions.setPadding(0, Tokens.dp(activity, Tokens.SPACE_8), 0, 0)

        val confirm = ActionView(
            activity,
            confirmLabel,
            Tokens.BG_WHITE,
            Tokens.TEXT_ON_LIGHT,
            object : Runnable {
                override fun run() {
                    dialog.dismiss()
                    onConfirm.run()
                }
            },
            true,
        )
        confirm.setTypeface(null, Typeface.BOLD)

        val confirmRadius = Tokens.dp(activity, Tokens.ACTION_RADIUS_DP).toFloat()
        val confirmBg = GradientDrawable()
        confirmBg.setColor(Tokens.BG_WHITE)
        confirmBg.setCornerRadius(confirmRadius)
        val confirmMask = GradientDrawable()
        confirmMask.setColor(Color.WHITE)
        confirmMask.setCornerRadius(confirmRadius)
        confirm.setBackground(
            RippleDrawable(ColorStateList.valueOf(Tokens.RIPPLE_DARK), confirmBg, confirmMask),
        )

        // The row holds one action, so it takes the full width. It used to carry a left margin meant
        // to separate two buttons, which only pushed a single one off centre.
        actions.addView(
            confirm,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ),
        )

        column.addView(actions)
        return column
    }

    private fun panelBackground(context: Context): Drawable {
        val panel = GradientDrawable()
        panel.setShape(GradientDrawable.RECTANGLE)
        panel.setCornerRadius(Tokens.dp(context, Tokens.PANEL_RADIUS_DP).toFloat())
        panel.setColor(Tokens.PANEL)
        panel.setStroke(Tokens.dp(context, 1), Tokens.HAIRLINE)
        return panel
    }
}
