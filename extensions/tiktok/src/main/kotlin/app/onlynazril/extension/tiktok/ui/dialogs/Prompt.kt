package app.onlynazril.extension.tiktok.ui.dialogs

import android.app.Activity
import android.app.Dialog
import android.content.Context
import android.graphics.Typeface
import android.util.Log
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.ScrollView

import app.onlynazril.extension.tiktok.internal.Activities
import app.onlynazril.extension.tiktok.internal.Debug
import app.onlynazril.extension.tiktok.ui.components.ActionView
import app.onlynazril.extension.tiktok.ui.support.horizontalLayout
import app.onlynazril.extension.tiktok.ui.support.linearParams
import app.onlynazril.extension.tiktok.ui.support.setPaddingDp
import app.onlynazril.extension.tiktok.ui.support.textView
import app.onlynazril.extension.tiktok.ui.theme.Tokens
import app.onlynazril.extension.tiktok.ui.theme.dp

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

    private val NO_OP = Runnable {}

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
            activity.runOnUiThread {
                display(activity, title, message, DISMISS, NO_OP, null, true)
            }
        } catch (t: Throwable) {
            if (Debug.verbose()) Log.w(TAG, "prompt failed", t)
        }
    }

    /** Shows the prompt, or drops the request when one is already up. Nothing else is required. */
    @JvmStatic
    fun show(context: Context?, title: String?, message: String?, onConfirm: Runnable) {
        show(context, title, message, CONFIRM, onConfirm, null)
    }

    @JvmStatic
    fun show(
        context: Context?,
        title: String?,
        message: String?,
        onConfirm: Runnable,
        onDismiss: Runnable?,
    ) {
        show(context, title, message, CONFIRM, onConfirm, onDismiss)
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
        show(context, title, message, confirmLabel, onConfirm, null)
    }

    @JvmStatic
    fun show(
        context: Context?,
        title: String?,
        message: String?,
        confirmLabel: String?,
        onConfirm: Runnable,
        onDismiss: Runnable?,
    ) {
        try {
            if (showing) return
            val activity = Activities.of(context)
            if (activity == null || activity.isFinishing) return
            activity.runOnUiThread {
                display(activity, title, message, confirmLabel, onConfirm, onDismiss, false)
            }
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
        onDismiss: Runnable?,
        scrollable: Boolean,
    ) {
        try {
            val dialog = DialogKit.create(activity)
            val confirmed = booleanArrayOf(false)
            val confirmAction = Runnable {
                confirmed[0] = true
                onConfirm.run()
            }
            dialog.setContentView(
                panel(activity, dialog, title, message, confirmLabel, confirmAction, scrollable),
            )
            dialog.setOnDismissListener {
                showing = false
                if (!confirmed[0]) onDismiss?.run()
            }
            // The one width every dialog uses, so a panel does not change size from one row to
            // the next.
            DialogKit.configureWindow(dialog, activity)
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
        val column = DialogKit.column(activity)

        // Title and message run the panel's full width and centre their text in it, so the content
        // reads as one centred block while the actions keep the bottom-right corner. Either may be
        // left out: a prompt that says everything in one line passes only a title.
        if (!title.isNullOrEmpty()) {
            val heading = activity.textView(
                text = title,
                sizeSp = Tokens.PANEL_TITLE_SP,
                bold = true,
                gravity = Gravity.CENTER,
            )
            heading.setLineSpacing(activity.dp(Tokens.SPACE_1).toFloat(), 1f)
            column.addView(heading, activity.linearParams())
        }

        if (!message.isNullOrEmpty()) {
            val body = activity.textView(
                text = message,
                sizeSp = Tokens.SUBTITLE_SP,
                color = Tokens.TEXT_SECONDARY,
                gravity = Gravity.CENTER,
            )
            body.setLineSpacing(activity.dp(Tokens.SPACE_2).toFloat(), 1f)
            // Keep the title-to-body gap equal to the body-to-actions gap below.
            val bodyParams = activity.linearParams(
                topDp = if (!title.isNullOrEmpty()) Tokens.SPACE_4 else 0,
            )
            if (!scrollable) {
                column.addView(body, bodyParams)
            } else {
                // The text keeps its own height inside a scrolling frame, so the panel is never
                // taller than the window and a long disclaimer is reachable instead of clipped. The
                // frame is capped against the window through its layout height: given only
                // WRAP_CONTENT it grows to fit its text and then scrolls nothing, and the dialog
                // runs off the screen instead of scrolling.
                val frame = ScrollView(activity)
                frame.isFillViewport = false
                val windowHeight = activity.resources.displayMetrics.heightPixels
                // Half the window, capped: the panel also carries its inset, a title and a button,
                // and the three together have to stay inside the window on a short one.
                bodyParams.height = Math.round(windowHeight * 0.45f)
                frame.layoutParams = bodyParams
                frame.addView(body)
                column.addView(frame)
            }
        }

        // Match the title-to-body gap so the panel reads with one vertical rhythm.
        val actions = activity.horizontalLayout()
        actions.setPaddingDp(0, Tokens.SPACE_4, 0, 0)

        val confirm = ActionView(
            activity,
            confirmLabel,
            Tokens.BG_WHITE,
            Tokens.TEXT_ON_LIGHT,
            {
                dialog.dismiss()
                onConfirm.run()
            },
            true,
        ).apply {
            setTypeface(null, Typeface.BOLD)
            usePrimaryFill()
        }
        actions.addView(confirm, activity.linearParams())

        column.addView(actions)
        return column
    }
}
