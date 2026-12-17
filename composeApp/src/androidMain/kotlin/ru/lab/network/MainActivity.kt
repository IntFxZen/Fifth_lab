package ru.lab.network

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.Modifier

class MainActivity : ComponentActivity() {
    private val open = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) try {
            contentResolver.openInputStream(uri)?.bufferedReader()?.use {
                val text = it.readText()
                require(text.length <= 100_000) { "Файл слишком большой." }
                MobileFiles.loaded?.invoke(text)
            }
        } catch (e: Exception) { MobileFiles.error?.invoke(e.message ?: "Ошибка чтения") }
    }
    private val save = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) try {
            contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(MobileFiles.contents) }
            MobileFiles.saved?.invoke()
        } catch (e: Exception) { MobileFiles.error?.invoke(e.message ?: "Ошибка записи") }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MobileFiles.open = { open.launch(arrayOf("application/json", "text/plain")) }
        MobileFiles.save = { save.launch("network.json") }
        setContent { Box(Modifier.fillMaxSize().safeDrawingPadding()) { App() } }
    }
}

private object MobileFiles {
    var open: (() -> Unit)? = null
    var save: (() -> Unit)? = null
    var loaded: ((String) -> Unit)? = null
    var saved: (() -> Unit)? = null
    var error: ((String) -> Unit)? = null
    var contents = ""
}

actual fun openNetworkFile(onLoaded: (String) -> Unit, onError: (String) -> Unit) {
    MobileFiles.loaded = onLoaded; MobileFiles.error = onError
    MobileFiles.open?.invoke()
}
actual fun saveNetworkFile(contents: String, onSaved: () -> Unit, onError: (String) -> Unit) {
    MobileFiles.contents = contents; MobileFiles.saved = onSaved; MobileFiles.error = onError
    MobileFiles.save?.invoke()
}
