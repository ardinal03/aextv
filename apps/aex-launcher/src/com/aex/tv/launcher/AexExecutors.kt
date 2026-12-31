package com.aex.tv.launcher

import android.os.Handler
import android.os.Looper
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future

/** Bounded 2-thread background executor + main-thread handler to prevent unbounded Thread spawning on 1 GB STBs. */
object AexExecutors {
    val main = Handler(Looper.getMainLooper())
    val io: ExecutorService = Executors.newFixedThreadPool(2) { r ->
        Thread(r, "aex-launcher-io").apply {
            isDaemon = true
            priority = Thread.NORM_PRIORITY - 1
        }
    }

    fun submit(task: Runnable): Future<*> = io.submit(task)
}
