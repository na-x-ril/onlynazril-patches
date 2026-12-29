@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.about

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

import app.onlynazril.extension.tiktok.ui.components.ActionView
import app.onlynazril.extension.tiktok.ui.components.RowView
import app.onlynazril.extension.tiktok.ui.components.SectionHeader
import app.onlynazril.extension.tiktok.ui.components.SettingRow
import app.onlynazril.extension.tiktok.ui.components.ToggleView
import app.onlynazril.extension.tiktok.ui.pages.support.StateSink
import app.onlynazril.extension.tiktok.ui.theme.Fonts
import app.onlynazril.extension.tiktok.ui.theme.Tokens

/** Renders [AboutUiState] into the About page rows; it never reads settings or runs actions. */
internal class AboutPageView(
    private val context: Context,
    private val content: LinearLayout,
) : StateSink<AboutUiState> {
    private var events: AboutEvents? = null
    private var verboseToggle: ToggleView? = null
    private var versionView: TextView? = null
    private var diagnosticsView: TextView? = null
    private var hasBoundVerbose = false
    private var boundVerbose = false
    private var boundVersion: String? = null
    private var boundDiagnostics: String? = null

    fun build(listener: AboutEvents) {
        if (events != null) return
        events = listener
        buildDiagnostics()
        buildDiagnosticsReport()
        buildActions()
    }

    private fun buildDiagnostics() {
        content.addView(SectionHeader.create(context, "Diagnostics"))
        val toggle = SettingRow.toggle(
            context,
            false,
            object : ToggleView.OnCheckedChangeListener {
                override fun onCheckedChanged(checked: Boolean) {
                    val current = events
                    if (current != null) current.onVerboseChanged(checked)
                }
            },
        )
        verboseToggle = toggle
        content.addView(
            RowView(
                context,
                "Verbose diagnostics",
                "On, the extension logs every line, the app frames and the higher budgets. Off, "
                    + "it writes nothing. Costs CPU; off by default.",
                toggle,
            ),
        )
        content.addView(SettingRow.divider(context))
        val version = SettingRow.description(context, " ")
        versionView = version
        content.addView(version)
    }

    private fun buildDiagnosticsReport() {
        val view = TextView(context)
        view.setTextSize(Tokens.ROW_SUMMARY_SP)
        view.setTextColor(Tokens.TEXT_SECONDARY)
        view.setTypeface(Fonts.face(false))
        view.setLineSpacing(Tokens.dp(context, Tokens.SPACE_1).toFloat(), 1f)
        view.setPadding(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_2),
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_4),
        )
        view.setClickable(true)
        view.setOnClickListener(object : View.OnClickListener {
            override fun onClick(clicked: View?) {
                val current = events
                if (current != null) current.onDiagnosticsClicked()
            }
        })
        diagnosticsView = view
        content.addView(view)
    }

    private fun buildActions() {
        val row = LinearLayout(context)
        row.setOrientation(LinearLayout.HORIZONTAL)
        row.setGravity(Gravity.END)
        row.setPadding(
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_2),
            Tokens.dp(context, Tokens.SPACE_4),
            Tokens.dp(context, Tokens.SPACE_6),
        )
        row.addView(
            ActionView(
                context,
                "Restart",
                object : Runnable {
                    override fun run() {
                        val current = events
                        if (current != null) current.onRestartClicked()
                    }
                },
                true,
            ),
        )
        content.addView(row)
    }

    override fun render(state: AboutUiState) {
        val toggle = verboseToggle
        if (toggle != null) {
            if (!hasBoundVerbose || boundVerbose != state.verbose) {
                toggle.setChecked(state.verbose)
                boundVerbose = state.verbose
                hasBoundVerbose = true
            }
        }
        val version = versionView
        if (version != null) {
            val previous = boundVersion
            if (previous == null || !previous.equals(state.versionSummary)) {
                version.setText(state.versionSummary)
                boundVersion = state.versionSummary
            }
        }
        val diagnostics = diagnosticsView
        if (diagnostics != null) {
            val previous = boundDiagnostics
            if (previous == null || !previous.equals(state.diagnostics)) {
                diagnostics.setText(state.diagnostics + "\nTap to copy")
                boundDiagnostics = state.diagnostics
            }
        }
    }
}
