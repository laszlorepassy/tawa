package hu.repassylaszlo.tawa.core.ui

internal actual fun bundledText(path: String): String? =
    Paragraph::class.java.getResourceAsStream(path)?.bufferedReader()?.use { it.readText() }
