package com.ar1325.jarvis.platform.voice

/** Identifies the Android process involved in a wake-word activation attempt. */
enum class WakeWordProcessRole {
    MAIN_APP,
    WAKE_WORD_SERVICE,
    OTHER
}

object WakeWordProcessIdentity {
    fun classify(packageName: String, processName: String): WakeWordProcessRole {
        if (packageName.isBlank() || processName.isBlank()) return WakeWordProcessRole.OTHER
        return when (processName) {
            packageName -> WakeWordProcessRole.MAIN_APP
            "$packageName:wakeword" -> WakeWordProcessRole.WAKE_WORD_SERVICE
            else -> WakeWordProcessRole.OTHER
        }
    }

    fun isWakeWordRelated(packageName: String, processName: String): Boolean =
        classify(packageName, processName) != WakeWordProcessRole.OTHER
}
