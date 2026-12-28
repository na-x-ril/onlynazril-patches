@file:Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")

package app.onlynazril.extension.tiktok.ui.pages.content

import android.content.Context
import android.content.Intent

import java.util.ArrayList
import java.util.Collections

import app.onlynazril.extension.tiktok.REQUEST_PICK_FONT
import app.onlynazril.extension.tiktok.internal.Activities
import app.onlynazril.extension.tiktok.internal.RestartPrompt
import app.onlynazril.extension.tiktok.settings.CommentCopySettings
import app.onlynazril.extension.tiktok.settings.CommentTranslateSettings
import app.onlynazril.extension.tiktok.settings.ProfileBgSettings
import app.onlynazril.extension.tiktok.settings.clearFonts as clearFontFiles
import app.onlynazril.extension.tiktok.settings.deleteFont as deleteFontFile
import app.onlynazril.extension.tiktok.settings.isEnabled as fontEnabled
import app.onlynazril.extension.tiktok.settings.list as fontNames
import app.onlynazril.extension.tiktok.settings.refresh as refreshFonts
import app.onlynazril.extension.tiktok.settings.select as selectFont
import app.onlynazril.extension.tiktok.settings.selected as fontSelected
import app.onlynazril.extension.tiktok.settings.setEnabled as setFontEnabled
import app.onlynazril.extension.tiktok.ui.dialogs.Prompt
import app.onlynazril.extension.tiktok.ui.pages.support.StateController

internal interface ContentEvents {
    fun onCommentCopyChanged(checked: Boolean)
    fun onCommentTranslateChanged(checked: Boolean)
    fun onProfileBackgroundChanged(checked: Boolean)
    fun onFontEnabledChanged(checked: Boolean)
    fun onPickFont()
    fun onSelectFont(name: String)
    fun onDeleteFont(name: String)
    fun onClearFontsClicked()
}

/**
 * Owns the Content & appearance page's settings reads, writes and side effects. The view only
 * binds a snapshot and forwards user events here.
 */
internal class ContentController(context: Context) :
    StateController<ContentUiState>(context),
    ContentEvents {

    private var fontsLoaded = false

    override fun onCommentCopyChanged(checked: Boolean) {
        if (closing) return
        CommentCopySettings.setEnabled(context, checked)
        publish(readState())
    }

    override fun onCommentTranslateChanged(checked: Boolean) {
        if (closing) return
        CommentTranslateSettings.setEnabled(context, checked)
        publish(readState())
    }

    override fun onProfileBackgroundChanged(checked: Boolean) {
        if (closing) return
        ProfileBgSettings.setEnabled(context, checked)
        publish(readState())
    }

    override fun onFontEnabledChanged(checked: Boolean) {
        if (closing) return
        setFontEnabled(context, checked)
        publish(readState())
    }

    override fun onPickFont() {
        if (closing) return
        val activity = Activities.of(context)
        if (activity == null || activity.isFinishing) return
        val pick = Intent(Intent.ACTION_OPEN_DOCUMENT)
        pick.addCategory(Intent.CATEGORY_OPENABLE)
        pick.setType("*/*")
        pick.putExtra(
            Intent.EXTRA_MIME_TYPES,
            arrayOf(
                "font/ttf",
                "font/otf",
                "application/x-font-ttf",
                "application/x-font-otf",
                "application/octet-stream",
            ),
        )
        activity.startActivityForResult(pick, REQUEST_PICK_FONT)
    }

    override fun onSelectFont(name: String) {
        if (closing) return
        selectFont(context, name)
        fontsLoaded = false
        RestartPrompt.askNow(context)
        publish(readState())
    }

    override fun onDeleteFont(name: String) {
        if (closing) return
        deleteFontFile(context, name)
        fontsLoaded = false
        RestartPrompt.askNow(context)
        publish(readState())
    }

    override fun onClearFontsClicked() {
        if (closing) return
        Prompt.show(
            context,
            "Clear all fonts",
            "Remove every imported font? The app then draws with its own faces.",
            "Remove all",
            object : Runnable {
                override fun run() {
                    if (closing) return
                    clearFontFiles(context)
                    fontsLoaded = false
                    RestartPrompt.askNow(context)
                    publish(readState())
                }
            },
        )
    }

    override fun readState(): ContentUiState {
        if (!fontsLoaded) {
            refreshFonts()
            fontsLoaded = true
        }
        val names = fontNames(context)
        val frozen: List<String> = if (names.isEmpty()) {
            Collections.emptyList<String>()
        } else {
            Collections.unmodifiableList(ArrayList<String>(names))
        }
        return ContentUiState(
            CommentCopySettings.isEnabled(context),
            CommentTranslateSettings.isEnabled(context),
            ProfileBgSettings.isEnabled(context),
            fontEnabled(context),
            frozen,
            fontSelected(context),
        )
    }
}
