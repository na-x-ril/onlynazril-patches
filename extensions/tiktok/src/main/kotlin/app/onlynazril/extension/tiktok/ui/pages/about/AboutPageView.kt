package app.onlynazril.extension.tiktok.ui.pages.about

import android.content.Context
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView

import app.onlynazril.extension.tiktok.ui.components.ActionView
import app.onlynazril.extension.tiktok.ui.components.RowView
import app.onlynazril.extension.tiktok.ui.components.SectionHeader
import app.onlynazril.extension.tiktok.ui.components.SettingRow
import app.onlynazril.extension.tiktok.ui.components.ToggleView
import app.onlynazril.extension.tiktok.ui.pages.support.StateSink
import app.onlynazril.extension.tiktok.ui.support.horizontalLayout
import app.onlynazril.extension.tiktok.ui.support.onClick
import app.onlynazril.extension.tiktok.ui.support.setPaddingDp
import app.onlynazril.extension.tiktok.ui.support.textView
import app.onlynazril.extension.tiktok.ui.theme.Tokens
import app.onlynazril.extension.tiktok.ui.theme.dp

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
        val toggle = SettingRow.toggle(context, false) { checked ->
            events?.onVerboseChanged(checked)
        }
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
        val view = context.textView(
            sizeSp = Tokens.ROW_SUMMARY_SP,
            color = Tokens.TEXT_SECONDARY,
        ).apply {
            setLineSpacing(context.dp(Tokens.SPACE_1).toFloat(), 1f)
            setPaddingDp(Tokens.SPACE_4, Tokens.SPACE_2, Tokens.SPACE_4, Tokens.SPACE_4)
            isClickable = true
            onClick { events?.onDiagnosticsClicked() }
        }
        diagnosticsView = view
        content.addView(view)
    }

    private fun buildActions() {
        val row = context.horizontalLayout(Gravity.END)
        row.setPaddingDp(Tokens.SPACE_4, Tokens.SPACE_2, Tokens.SPACE_4, Tokens.SPACE_6)
        row.addView(
            ActionView(
                context,
                "Restart",
                { events?.onRestartClicked() },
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
            if (previous == null || previous != state.versionSummary) {
                version.text = state.versionSummary
                boundVersion = state.versionSummary
            }
        }
        val diagnostics = diagnosticsView
        if (diagnostics != null) {
            val previous = boundDiagnostics
            if (previous == null || previous != state.diagnostics) {
                diagnostics.text = state.diagnostics + "\nTap to copy"
                boundDiagnostics = state.diagnostics
            }
        }
    }
}
