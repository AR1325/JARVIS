package com.ar1325.jarvis.platform.media

import android.content.ComponentName
import android.content.Context
import android.media.session.MediaSessionManager
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat
import com.ar1325.jarvis.core.skills.SkillResult

enum class MediaAction {
    PLAY, PAUSE, NEXT, PREVIOUS
}

/**
 * Uses Android's public media-session API.
 * No Shizuku, root, or shell access is needed for media transport controls.
 */
class MediaSessionGateway(context: Context) {
    private val appContext = context.applicationContext

    fun hasNotificationAccess(): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(appContext)
            .contains(appContext.packageName)

    fun perform(action: MediaAction): SkillResult {
        if (!hasNotificationAccess()) {
            return SkillResult(
                false,
                "Falta habilitar el acceso de notificaciones de JARVIS para controlar sesiones multimedia."
            )
        }

        val manager = appContext.getSystemService(MediaSessionManager::class.java)
            ?: return SkillResult(false, "Android no proporcionó MediaSessionManager.")

        val listener = ComponentName(appContext, JarvisNotificationListenerService::class.java)
        val controllers = try {
            manager.getActiveSessions(listener)
        } catch (_: SecurityException) {
            return SkillResult(false, "Android rechazó el acceso a sesiones. Revisa el permiso especial de JARVIS.")
        } catch (exception: RuntimeException) {
            return SkillResult(false, "No pude consultar sesiones multimedia: ${exception.message ?: "error del sistema"}.")
        }

        if (controllers.isEmpty()) {
            return SkillResult(false, "No encuentro sesiones multimedia activas. Abre tu reproductor y vuelve a intentarlo.")
        }

        val controller = chooseController(controllers, action)
            ?: return SkillResult(false, "No hay un reproductor disponible para esa orden.")

        val playbackState = controller.playbackState
        val requiredAction = when (action) {
            MediaAction.PLAY -> PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PLAY_PAUSE
            MediaAction.PAUSE -> PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE
            MediaAction.NEXT -> PlaybackState.ACTION_SKIP_TO_NEXT
            MediaAction.PREVIOUS -> PlaybackState.ACTION_SKIP_TO_PREVIOUS
        }

        if (playbackState != null && playbackState.actions != 0L &&
            (playbackState.actions and requiredAction) == 0L
        ) {
            return SkillResult(false, "El reproductor activo no admite esa operación.")
        }

        return try {
            when (action) {
                MediaAction.PLAY -> controller.transportControls.play()
                MediaAction.PAUSE -> controller.transportControls.pause()
                MediaAction.NEXT -> controller.transportControls.skipToNext()
                MediaAction.PREVIOUS -> controller.transportControls.skipToPrevious()
            }

            val appName = controller.packageName.substringAfterLast('.')
            val track = controller.metadata?.description?.title?.toString()
                ?.takeIf(String::isNotBlank)
            val target = track?.let { " «$it»" } ?: " en $appName"

            val message = when (action) {
                MediaAction.PLAY -> "Orden de reproducción enviada$target."
                MediaAction.PAUSE -> "Pausé la reproducción$target."
                MediaAction.NEXT -> "Pasando a la siguiente canción$target."
                MediaAction.PREVIOUS -> "Volviendo a la canción anterior$target."
            }
            SkillResult(true, message)
        } catch (exception: RuntimeException) {
            SkillResult(false, "El reproductor rechazó la orden: ${exception.message ?: "error desconocido"}.")
        }
    }

    private fun chooseController(
        controllers: List<MediaController>,
        action: MediaAction
    ): MediaController? = when (action) {
        MediaAction.PLAY -> controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PAUSED
        } ?: controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull()
        MediaAction.PAUSE, MediaAction.NEXT, MediaAction.PREVIOUS ->
            controllers.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
                ?: controllers.firstOrNull()
    }
}

/**
 * The user must explicitly enable this listener in Android settings.
 * JARVIS does not read or store notification contents.
 */
class JarvisNotificationListenerService : NotificationListenerService()
