package com.langsen.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context

var androidAppContext: Context? = null

actual fun copyToClipboard(text: String) {
    val ctx = androidAppContext ?: return
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("langsen", text))
}
