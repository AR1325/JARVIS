package com.ar1325.jarvis

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.ar1325.jarvis.core.commands.AssistantCommand
import com.ar1325.jarvis.core.commands.CommandRouter
import com.ar1325.jarvis.core.skills.MediaPlaybackSkill
import com.ar1325.jarvis.platform.media.MediaSessionGateway
import com.ar1325.jarvis.ui.JarvisHome
import com.ar1325.jarvis.ui.theme.JarvisTheme

class MainActivity : ComponentActivity() {
    private lateinit var mediaSessionGateway: MediaSessionGateway
    private lateinit var mediaPlaybackSkill: MediaPlaybackSkill

    private var hasNotificationAccess by mutableStateOf(false)
    private var feedback by mutableStateOf(
        "Núcleo iniciado. Escribe «menea la chapa» para probar la primera habilidad."
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        mediaSessionGateway = MediaSessionGateway(this)
        mediaPlaybackSkill = MediaPlaybackSkill(mediaSessionGateway)
        refreshPermissionState()

        setContent {
            JarvisTheme {
                JarvisHome(
                    hasNotificationAccess = hasNotificationAccess,
                    feedback = feedback,
                    onOpenNotificationSettings = {
                        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    },
                    onRunCommand = ::runCommand
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::mediaSessionGateway.isInitialized) refreshPermissionState()
    }

    private fun refreshPermissionState() {
        hasNotificationAccess = mediaSessionGateway.hasNotificationAccess()
    }

    private fun runCommand(rawCommand: String) {
        when (CommandRouter.route(rawCommand)) {
            AssistantCommand.PlayMedia -> feedback = mediaPlaybackSkill.execute().message
            is AssistantCommand.Unknown ->
                feedback = "Todavía no tengo una habilidad para esa orden. Prueba: «menea la chapa»."
        }
    }
}
