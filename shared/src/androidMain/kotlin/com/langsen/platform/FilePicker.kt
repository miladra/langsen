package com.langsen.platform

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

actual class FilePicker(private val activityProvider: () -> ComponentActivity) {

    actual suspend fun pickFileToRead(): String? =
        suspendCancellableCoroutine { cont ->
            val activity = activityProvider()
            if (activity.isDestroyed || activity.isFinishing) {
                cont.resume(null)
                return@suspendCancellableCoroutine
            }
            val key = "langsen_import_${System.currentTimeMillis()}"
            val launcher = activity.activityResultRegistry.register(
                key,
                ActivityResultContracts.OpenDocument()
            ) { uri: Uri? ->
                if (uri == null) {
                    cont.resume(null)
                    return@register
                }
                val content = runCatching {
                    activity.contentResolver.openInputStream(uri)
                        ?.bufferedReader()
                        ?.use { it.readText() }
                }.getOrNull()
                cont.resume(content)
            }
            launcher.launch(arrayOf("application/json", "text/plain", "*/*"))
            cont.invokeOnCancellation { launcher.unregister() }
        }

    actual suspend fun pickFileToWrite(content: String, suggestedName: String) {
        suspendCancellableCoroutine { cont ->
            val activity = activityProvider()
            if (activity.isDestroyed || activity.isFinishing) {
                cont.resume(Unit)
                return@suspendCancellableCoroutine
            }
            val key = "langsen_export_${System.currentTimeMillis()}"
            val launcher = activity.activityResultRegistry.register(
                key,
                ActivityResultContracts.CreateDocument("application/json")
            ) { uri: Uri? ->
                if (uri != null) {
                    runCatching {
                        activity.contentResolver.openOutputStream(uri)
                            ?.bufferedWriter()
                            ?.use { it.write(content) }
                    }
                }
                cont.resume(Unit)
            }
            launcher.launch(suggestedName)
            cont.invokeOnCancellation { launcher.unregister() }
        }
    }
}
