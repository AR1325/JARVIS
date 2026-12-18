package com.ar1325.jarvis.platform.shizuku

import android.os.Build
import android.os.Process
import androidx.annotation.Keep

/**
 * Runs in Shizuku's UserService process (shell UID with wireless debugging,
 * or root only when the user explicitly uses a rooted Shizuku backend).
 *
 * This first method is read-only and is only a connectivity/identity smoke test.
 * Privileged automation will be introduced as separate allowlisted AIDL methods.
 */
@Keep
class JarvisUserService : IJarvisUserService.Stub() {

    override fun getRuntimeInfo(): String {
        val identity = when (Process.myUid()) {
            0 -> "root"
            2000 -> "shell"
            else -> "uid:${Process.myUid()}"
        }
        return "UserService conectado · identidad $identity · Android API ${Build.VERSION.SDK_INT} · ${Build.MODEL}"
    }

    override fun exit() {
        destroy()
    }

    override fun destroy() {
        kotlin.system.exitProcess(0)
    }
}
