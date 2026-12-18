package com.ar1325.jarvis.core.skills

import android.content.Context
import android.content.Intent
import java.text.Normalizer
import java.util.Locale

class AppLaunchSkill(context: Context) {
    private val appContext = context.applicationContext
    private val packageManager = appContext.packageManager

    fun execute(requestedName: String): SkillResult {
        val query = normalize(requestedName)
        if (query.isBlank()) {
            return SkillResult(false, "Dime qué aplicación quieres abrir.")
        }

        val launcherIntent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)

        val matches = try {
            packageManager.queryIntentActivities(launcherIntent, 0)
        } catch (_: RuntimeException) {
            return SkillResult(false, "No pude consultar las aplicaciones instaladas.")
        }

        val candidates = matches.map { info ->
            val label = info.loadLabel(packageManager).toString()
            Triple(info, label, normalize(label))
        }

        val candidate = candidates.firstOrNull { it.third == query }
            ?: candidates.firstOrNull { (_, _, normalizedLabel) ->
                normalizedLabel.contains(query) || query.contains(normalizedLabel)
            }

        if (candidate == null) {
            return SkillResult(false, "No encontré una aplicación llamada «$requestedName».")
        }

        val (resolveInfo, label) = candidate
        val activity = resolveInfo.activityInfo
        val launchIntent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setClassName(activity.packageName, activity.name)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        return try {
            appContext.startActivity(launchIntent)
            SkillResult(true, "Abriendo $label.")
        } catch (exception: RuntimeException) {
            SkillResult(
                false,
                "No pude abrir $label: ${exception.message ?: "error del sistema"}."
            )
        }
    }

    private fun normalize(value: String): String =
        Normalizer.normalize(value, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .lowercase(Locale.ROOT)
            .replace(Regex("""[^a-z0-9 ]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
}
