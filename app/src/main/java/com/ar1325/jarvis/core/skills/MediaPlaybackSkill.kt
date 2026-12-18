package com.ar1325.jarvis.core.skills

import com.ar1325.jarvis.platform.media.MediaSessionGateway

data class SkillResult(
    val success: Boolean,
    val message: String
)

class MediaPlaybackSkill(
    private val mediaSessionGateway: MediaSessionGateway
) {
    fun execute(): SkillResult = mediaSessionGateway.play()
}
