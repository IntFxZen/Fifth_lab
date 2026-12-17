package ru.lab.network

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import kotlin.js.js

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    removeBootMessage()
    ComposeViewport { App() }
}

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun removeBootMessage(): Unit = js("document.getElementById('boot')?.remove()")
