package com.ghostalex07.kirkify.core.network

/** Receives one pre-sanitised line per HTTP exchange. */
fun interface HttpLogger {
    fun log(line: String)

    companion object {
        val None = HttpLogger { }
    }
}
