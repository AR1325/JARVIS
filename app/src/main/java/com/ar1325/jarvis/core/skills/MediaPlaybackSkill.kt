package com.ar1325.jarvis.core.skills

import com.ar1325.jarvis.platform.media.MediaAction
import com.ar1325.jarvis.platform.media.MediaSessionGateway

data class SkillResult(
    val success: Boolean,
    val message: String
)

/**
 * Controls the active media session. If there is no session at all, the first
 * PLAY request opens the configured default player instead of pretending that
 * playback started. Once the player publishes a session, Play is sent normally.
 */
class MediaPlaybackSkill(
    private val mediaSessionGateway: MediaSessionGateway,
    private val appLaunchSkill: AppLaunchSkill,
    private val defaultMusicPlayerLabel: String = "SimpMusic"
) {
    fun execute(action: MediaAction): SkillResult {
        val result = mediaSessionGateway.perform(action)
        if (action != MediaAction.PLAY || result.success ||
            !result.message.startsWith("No encuentro sesiones")
        ) {
            return result
        }

        val launch = appLaunchSkill.execute(defaultMusicPlayerLabel)
        return if (launch.success) {
            SkillResult(
                true,
                "Abrí $defaultMusicPlayerLabel. Todavía no había una sesión multimedia activa para enviar Play."
            )
        } else {
            SkillResult(
                false,
                "No encontré una sesión multimedia activa y tampoco pude abrir $defaultMusicPlayerLabel. ${result.message}"
            )
        }
    }
}
