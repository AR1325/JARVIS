package com.ar1325.jarvis.platform.media

import android.content.ComponentName
import android.content.Context
import android.media.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat
import com.ar1325.jarvis.core.skills.SkillResult

/**
 * Android's public media-session API is enough for this first skill.
 * No Shizuku, root, or shell access is needed.
 */
class MediaSessionGateway(context: Context) {
    private val appContext = context.applicationContext

    fun hasNotificationAccess(): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(appContext)
            .contains(appContext.packageName)

    fun play(): SkillResult {
        if (!hasNotificationAccess()) {
            return SkillResult(
                false,
                "Falta habilitar el acceso de notificaciones de JARVIS para controlar sesiones multimedia."
            )
        }

        val manager = appContext.getSystemService(MediaSessionManager::class.java)
            ?: return SkillResult(false, "Android no proporcionó MediaSessionManager.")

        val listener = ComponentName(
            appContext,
            JarvisNotificationListenerService::class.java
        )

        val controllers = try {
            manager.getActiveSessions(listener)
        } catch (_: SecurityException) {
            return SkillResult(
                false,
                "Android rechazó el acceso a sesiones. Revisa el permiso especial de JARVIS."
            )
        } catch (exception: RuntimeException) {
            return SkillResult(
                false,
                "No pude consultar las sesiones multimedia: ${exception.message ?: "error del sistema"}."
            )
        }

        if (controllers.isEmpty()) {
            return SkillResult(
                false,
                "No encuentro una sesión multimedia activa. Abre tu reproductor y vuelve a intentarlo."
            )
        }

        val controller = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PAUSED
        } ?: controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.first()

        val title = controller.metadata?.description?.title
            ?.toString()
            ?.takeIf(String::isNotBlank)

        return try {
            controller.transportControls.play()
            val destination = title?.let { " «$it»" } ?: " en ${controller.packageName}"
            SkillResult(true, "Orden de reproducción enviada$destination.")
        } catch (exception: RuntimeException) {
            SkillResult(
                false,
                "El reproductor rechazó la orden: ${exception.message ?: "error desconocido"}."
            )
        }
    }
}

/**
 * The user must explicitly enable this listener in Android settings.
 * JARVIS does not inspect or store notification contents.
 */
class JarvisNotificationListenerService : NotificationListenerService()
