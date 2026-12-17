@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package ru.lab.network

import androidx.compose.ui.window.ComposeUIViewController
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import platform.Foundation.*
import platform.UIKit.*
import platform.darwin.NSObject

fun MainViewController(): UIViewController = ComposeUIViewController {
    Box(Modifier.fillMaxSize().background(Color(0xFFF6F7F9)).safeDrawingPadding()) { App() }
}

private var retainedDelegate: PickerDelegate? = null
private fun presenter(): UIViewController? {
    var controller = UIApplication.sharedApplication.keyWindow?.rootViewController
    while (controller?.presentedViewController != null) controller = controller.presentedViewController
    return controller
}

private class PickerDelegate(val onLoaded: ((String) -> Unit)?, val onSaved: (() -> Unit)?, val onError: (String) -> Unit) : NSObject(), UIDocumentPickerDelegateProtocol {
    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
        val url = didPickDocumentsAtURLs.firstOrNull() as? NSURL ?: return
        try {
            if (onLoaded != null) {
                val scoped = url.startAccessingSecurityScopedResource()
                try {
                    val content = NSString.stringWithContentsOfURL(url, NSUTF8StringEncoding, null)
                        ?: error("Не удалось прочитать файл")
                    require(content.length <= 100_000) { "Файл слишком большой" }
                    onLoaded(content)
                } finally { if (scoped) url.stopAccessingSecurityScopedResource() }
            } else onSaved?.invoke()
        } catch (e: Exception) { onError(e.message ?: "Ошибка файла") }
        retainedDelegate = null
    }
    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) { retainedDelegate = null }
}

actual fun openNetworkFile(onLoaded: (String) -> Unit, onError: (String) -> Unit) {
    val picker = UIDocumentPickerViewController(documentTypes = listOf("public.json", "public.text"), inMode = UIDocumentPickerMode.UIDocumentPickerModeImport)
    retainedDelegate = PickerDelegate(onLoaded, null, onError)
    picker.delegate = retainedDelegate
    presenter()?.presentViewController(picker, true, null)
}
actual fun saveNetworkFile(contents: String, onSaved: () -> Unit, onError: (String) -> Unit) {
    val path = NSTemporaryDirectory() + "network.json"
    val ok = (contents as NSString).writeToFile(path, true, NSUTF8StringEncoding, null)
    if (!ok) { onError("Не удалось записать файл"); return }
    val picker = UIDocumentPickerViewController(uRL = NSURL.fileURLWithPath(path), inMode = UIDocumentPickerMode.UIDocumentPickerModeExportToService)
    retainedDelegate = PickerDelegate(null, onSaved, onError)
    picker.delegate = retainedDelegate
    presenter()?.presentViewController(picker, true, null)
}
