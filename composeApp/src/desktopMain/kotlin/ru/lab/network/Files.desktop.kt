package ru.lab.network

import java.awt.FileDialog
import java.awt.Frame
import java.io.File

actual fun openNetworkFile(onLoaded: (String) -> Unit, onError: (String) -> Unit) {
    val dialog = FileDialog(null as Frame?, "Открыть топологию JSON", FileDialog.LOAD)
    try {
        dialog.isVisible = true
        val name = dialog.file ?: return
        val file = File(dialog.directory, name)
        require(file.length() <= 100_000) { "Размер файла должен быть не больше 100 КБ." }
        onLoaded(file.readText(Charsets.UTF_8))
    } catch (e: Exception) {
        onError(e.message ?: "Не удалось прочитать файл.")
    } finally {
        dialog.dispose()
    }
}

actual fun saveNetworkFile(contents: String, onSaved: () -> Unit, onError: (String) -> Unit) {
    val dialog = FileDialog(null as Frame?, "Сохранить топологию", FileDialog.SAVE)
    dialog.file = "network.json"
    try {
        dialog.isVisible = true
        val name = dialog.file ?: return
        File(dialog.directory, if (name.endsWith(".json", true)) name else "$name.json").writeText(contents, Charsets.UTF_8)
        onSaved()
    } catch (e: Exception) {
        onError(e.message ?: "Не удалось сохранить файл.")
    } finally {
        dialog.dispose()
    }
}
