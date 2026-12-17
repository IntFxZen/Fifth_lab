package ru.lab.network

import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.awt.Dimension

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "Сеть / 05 — Анализ пропускной способности",
        state = rememberWindowState(width = 1320.dp, height = 900.dp),
    ) {
        window.minimumSize = Dimension(850, 680)
        App()
    }
}
