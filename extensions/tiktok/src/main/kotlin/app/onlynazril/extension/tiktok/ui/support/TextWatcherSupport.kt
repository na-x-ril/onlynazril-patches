package app.onlynazril.extension.tiktok.ui.support

import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText

/** One-line text-change callback so callers never repeat a empty TextWatcher. */
internal fun EditText.onTextChanged(action: (String) -> Unit) {
    addTextChangedListener(object : TextWatcher {
        override fun beforeTextChanged(text: CharSequence?, start: Int, count: Int, after: Int) {}

        override fun onTextChanged(text: CharSequence?, start: Int, before: Int, count: Int) {}

        override fun afterTextChanged(text: Editable?) {
            action(text?.toString().orEmpty())
        }
    })
}
