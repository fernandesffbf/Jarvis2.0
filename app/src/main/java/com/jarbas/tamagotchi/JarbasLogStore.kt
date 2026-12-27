package com.jarbas.tamagotchi

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class JarbasLogStore(private val context: Context) {
    private val logFile get() = File(context.filesDir, "jarbas_error.log")

    fun append(tag: String, error: Throwable) {
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        val line = "[$stamp] [$tag] ${error.javaClass.simpleName}: ${error.message}\n"
        context.filesDir.mkdirs()
        logFile.appendText(line)
    }

    fun readTail(maxChars: Int = 4000): String {
        if (!logFile.exists()) return "Sem logs de erro."
        val txt = logFile.readText()
        return if (txt.length <= maxChars) txt else txt.takeLast(maxChars)
    }
}
