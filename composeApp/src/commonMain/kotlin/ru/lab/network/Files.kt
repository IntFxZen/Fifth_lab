package ru.lab.network

expect fun openNetworkFile(onLoaded: (String) -> Unit, onError: (String) -> Unit)
expect fun saveNetworkFile(contents: String, onSaved: () -> Unit, onError: (String) -> Unit)
