package com.pfragman.fliplauncher

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder

/** Runs in the test APK's own process, which has no Kotlin library, so it stays this plain. */
class TestKeptService : Service() {
    override fun onBind(intent: Intent?): IBinder? = Binder()
}
