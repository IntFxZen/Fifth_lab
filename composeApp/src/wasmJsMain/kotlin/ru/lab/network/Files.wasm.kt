@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package ru.lab.network

import kotlin.js.js

actual fun openNetworkFile(onLoaded: (String) -> Unit, onError: (String) -> Unit) {
    pickJson({ onLoaded(it) }, { onError(it) })
}

actual fun saveNetworkFile(contents: String, onSaved: () -> Unit, onError: (String) -> Unit) {
    try {
        downloadJson(contents)
        onSaved()
    } catch (e: Exception) {
        onError(e.message ?: "Не удалось скачать файл.")
    }
}

private fun pickJson(onLoad: (String) -> Unit, onError: (String) -> Unit): Unit = js("""{
    const input = document.createElement('input');
    input.type = 'file'; input.accept = '.json,application/json';
    input.onchange = () => {
        const file = input.files[0];
        if (!file) return;
        if (file.size > 100000) { onError('Размер файла должен быть не больше 100 КБ.'); return; }
        const reader = new FileReader();
        reader.onload = () => onLoad(String(reader.result));
        reader.onerror = () => onError('Не удалось прочитать файл.');
        reader.readAsText(file, 'UTF-8');
    };
    input.click();
}""")

private fun downloadJson(text: String): Unit = js("""{
    const url = URL.createObjectURL(new Blob([text], {type: 'application/json;charset=utf-8'}));
    const a = document.createElement('a'); a.href = url; a.download = 'network.json';
    document.body.appendChild(a); a.click(); a.remove();
    setTimeout(() => URL.revokeObjectURL(url), 1000);
}""")
