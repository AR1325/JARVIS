package com.ar1325.jarvis.platform.voice

import android.content.Intent
import android.os.Bundle
import android.service.voice.VoiceInteractionSession
import android.service.voice.VoiceInteractionSessionService
import com.ar1325.jarvis.MainActivity

/**
 * Minimal system-assistant session. A system assistant gesture opens the JARVIS panel.
 * This does not claim to activate the custom spoken wake word yet.
 */
class JarvisVoiceInteractionSessionService : VoiceInteractionSessionService() {
    override fun onNewSession(args: Bundle?): VoiceInteractionSession =
        object : VoiceInteractionSession(this@JarvisVoiceInteractionSessionService) {
            override fun onShow(args: Bundle?, showFlags: Int) {
                super.onShow(args, showFlags)
                val intent = Intent(this@JarvisVoiceInteractionSessionService, MainActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                startAssistantActivity(intent)
                hide()
            }
        }
}
