package com.ar1325.jarvis.platform.voice

import android.service.voice.VoiceInteractionService

/**
 * Registration point for Android's assistant role.
 * Keep this service lightweight; the custom wake-word runtime is a separate component.
 */
class JarvisVoiceInteractionService : VoiceInteractionService()
