package com.missedcall.reporter

import java.util.concurrent.Executors

object Runner {
    private val ex = Executors.newSingleThreadExecutor()
    fun run(f: () -> Unit) { ex.execute { try { f() } catch (e: Exception) { } } }
}
