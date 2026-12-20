package com.langsen.platform

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSData
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.Foundation.writeToURL
import platform.UniformTypeIdentifiers.UTTypeJSON
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.darwin.NSObject
import kotlin.coroutines.resume

@OptIn(BetaInteropApi::class, ExperimentalForeignApi::class)
actual class FilePicker {

    actual suspend fun pickFileToRead(): String? =
        suspendCancellableCoroutine { cont ->
            val delegate = object : NSObject(), UIDocumentPickerDelegateProtocol {
                override fun documentPicker(
                    controller: UIDocumentPickerViewController,
                    didPickDocumentsAtURLs: List<*>
                ) {
                    val url = didPickDocumentsAtURLs.firstOrNull() as? NSURL
                    if (url == null) {
                        cont.resume(null)
                        return
                    }
                    url.startAccessingSecurityScopedResource()
                    val text = runCatching {
                        val data = NSData.create(contentsOfURL = url)
                        data?.let { NSString.create(it, NSUTF8StringEncoding) as? String }
                    }.getOrNull()
                    url.stopAccessingSecurityScopedResource()
                    cont.resume(text)
                }

                override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
                    cont.resume(null)
                }
            }
            val picker = UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeJSON))
            picker.delegate = delegate
            picker.allowsMultipleSelection = false
            topViewController()?.presentViewController(picker, animated = true, completion = null)
                ?: cont.resume(null)
        }

    actual suspend fun pickFileToWrite(content: String, suggestedName: String) {
        suspendCancellableCoroutine { cont ->
            val tmpUrl = NSURL.fileURLWithPath(NSTemporaryDirectory() + suggestedName)
            val data = (content as NSString).dataUsingEncoding(NSUTF8StringEncoding)
            data?.writeToURL(tmpUrl, atomically = true)

            val delegate = object : NSObject(), UIDocumentPickerDelegateProtocol {
                override fun documentPicker(
                    controller: UIDocumentPickerViewController,
                    didPickDocumentsAtURLs: List<*>
                ) {
                    cont.resume(Unit)
                }

                override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
                    cont.resume(Unit)
                }
            }
            val picker = UIDocumentPickerViewController(forExportingURLs = listOf(tmpUrl))
            picker.delegate = delegate
            topViewController()?.presentViewController(picker, animated = true, completion = null)
                ?: cont.resume(Unit)
        }
    }

    private fun topViewController(): UIViewController? {
        val scene = UIApplication.sharedApplication.connectedScenes
            .filterIsInstance<UIWindowScene>()
            .firstOrNull()
        val window = scene?.windows?.filterIsInstance<UIWindow>()
            ?.firstOrNull { it.isKeyWindow() }
        return window?.rootViewController?.topMost()
    }
}

private fun UIViewController.topMost(): UIViewController =
    presentedViewController?.topMost() ?: this
