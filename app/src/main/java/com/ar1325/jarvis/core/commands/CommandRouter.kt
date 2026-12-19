package com.ar1325.jarvis.core.commands

import java.text.Normalizer
import java.util.Locale

sealed interface AssistantCommand {
    data object PlayMedia : AssistantCommand
    data object PauseMedia : AssistantCommand
    data object NextTrack : AssistantCommand
    data object PreviousTrack : AssistantCommand
    data object VolumeUp : AssistantCommand
    data object VolumeDown : AssistantCommand
    data object EnableWifi : AssistantCommand
    data object DisableWifi : AssistantCommand
    data class OpenApp(val appName: String) : AssistantCommand
    data class SetScreenBrightness(val percent: Int) : AssistantCommand
    data class AdjustScreenBrightness(val deltaPercent: Int) : AssistantCommand
    data class SetBatterySaverEnabled(val enabled: Boolean) : AssistantCommand
    data class SetAutoRotateEnabled(val enabled: Boolean) : AssistantCommand
    data class SetAutoBrightnessEnabled(val enabled: Boolean) : AssistantCommand
    data object GetBatteryStatus : AssistantCommand
    data class Unknown(val originalText: String) : AssistantCommand
}

object CommandRouter {
    private val playPhrases = setOf(
        "menea la chapa", "pon musica", "pon la musica", "pon algo de musica",
        "ponme musica", "ponme algo de musica", "poner musica", "poner la musica",
        "reproduce musica", "reproduce la musica", "reproducir musica", "reproduces musica",
        "me reproduces musica", "puedes reproducir musica", "dale play", "pon play",
        "sigue la musica", "continua la musica"
    )
    private val brightnessUpPhrases = setOf(
        "sube brillo", "sube el brillo", "sube la luminosidad",
        "aumenta brillo", "aumenta el brillo", "aumenta la luminosidad",
        "incrementa el brillo", "mas brillo", "mas luminosidad",
        "sube un poco el brillo", "subir un poco el brillo", "subir el brillo",
        "subir brillo", "subes el brillo", "subes un poco el brillo",
        "subas el brillo", "subas un poco el brillo",
        "aumenta un poco el brillo", "aumentar el brillo",
        "sube el brillo un poco", "sube brillo un poco",
        "subeme el brillo", "subeme un poco el brillo", "subeme la luminosidad",
        "haz la pantalla mas brillante", "quiero mas brillo", "necesito mas brillo"
    )
    private val brightnessDownPhrases = setOf(
        "baja brillo", "baja el brillo", "baja la luminosidad",
        "reduce brillo", "reduce el brillo", "reduce la luminosidad",
        "disminuye el brillo", "menos brillo", "menos luminosidad",
        "baja un poco el brillo", "bajar un poco el brillo", "bajar el brillo",
        "bajar brillo", "bajas el brillo", "bajes el brillo",
        "reduce un poco el brillo", "reducir el brillo",
        "baja el brillo un poco", "baja la luminosidad un poco",
        "bajame un poco la luminosidad", "bajame un poco el brillo",
        "haz la pantalla menos brillante"
    )
    private val pausePhrases = setOf(
        "pausa", "pausa la musica", "pausa la reproduccion", "deten la musica",
        "para la musica", "deten la reproduccion", "stop"
    )
    private val nextPhrases = setOf(
        "siguiente", "siguiente cancion", "pasa la cancion", "pasa esa",
        "otra cancion", "cambia de cancion", "next"
    )
    private val previousPhrases = setOf(
        "anterior", "cancion anterior", "vuelve a la anterior",
        "regresa a la anterior", "previous"
    )
    private val volumeUpPhrases = setOf(
        "sube volumen", "sube el volumen", "subir volumen", "subir el volumen",
        "subele", "mas volumen", "aumenta volumen", "aumenta el volumen", "aumentar el volumen"
    )
    private val volumeDownPhrases = setOf(
        "baja volumen", "baja el volumen", "bajar volumen", "bajar el volumen",
        "bajale", "menos volumen", "disminuye volumen", "disminuye el volumen", "reducir el volumen"
    )
    private val enableWifiPhrases = setOf(
        "activa wifi", "activa el wifi", "activa wi-fi", "activa el wi-fi",
        "enciende wifi", "enciende el wifi", "enciende wi-fi", "enciende el wi-fi",
        "prende wifi", "prende el wifi", "prende wi-fi", "prende el wi-fi"
    )
    private val disableWifiPhrases = setOf(
        "desactiva wifi", "desactiva el wifi", "desactiva wi-fi", "desactiva el wi-fi",
        "apaga wifi", "apaga el wifi", "apaga wi-fi", "apaga el wi-fi",
        "desconecta wifi", "desconecta el wifi"
    )
    private val enableBatterySaverPhrases = setOf(
        "activa ahorro de bateria", "activa el ahorro de bateria",
        "activa modo ahorro de bateria", "activa el modo ahorro de bateria",
        "enciende ahorro de bateria", "enciende el ahorro de bateria",
        "activa ahorro de energia", "activa el ahorro de energia"
    )
    private val disableBatterySaverPhrases = setOf(
        "desactiva ahorro de bateria", "desactiva el ahorro de bateria",
        "desactiva modo ahorro de bateria", "desactiva el modo ahorro de bateria",
        "apaga ahorro de bateria", "apaga el ahorro de bateria",
        "desactiva ahorro de energia", "desactiva el ahorro de energia"
    )
    private val enableAutoRotatePhrases = setOf(
        "activa rotacion automatica", "activa la rotacion automatica",
        "activa el giro automatico", "enciende rotacion automatica",
        "enciende la rotacion automatica", "permite rotacion automatica"
    )
    private val disableAutoRotatePhrases = setOf(
        "desactiva rotacion automatica", "desactiva la rotacion automatica",
        "desactiva el giro automatico", "bloquea la rotacion",
        "bloquea la pantalla en vertical", "bloquea el giro"
    )
    private val enableAutoBrightnessPhrases = setOf(
        "activa brillo automatico", "activa el brillo automatico",
        "enciende brillo automatico", "enciende el brillo automatico"
    )
    private val disableAutoBrightnessPhrases = setOf(
        "desactiva brillo automatico", "desactiva el brillo automatico",
        "apaga brillo automatico", "apaga el brillo automatico"
    )
    private val batteryStatusPhrases = setOf(
        "cuanta bateria tengo", "cuanta bateria me queda", "nivel de bateria",
        "estado de bateria", "como esta la bateria", "porcentaje de bateria"
    )
    private val brightnessPattern = Regex(
        """^(?:(?:pon|ponme|ajusta|ajustame|establece|cambia|sube|aumenta|baja|reduce|disminuye) )?(?:(?:el|la) )?(?:brillo|luminosidad)(?: de (?:la )?(?:pantalla|display))? (?:al|a|en|hasta) (100|[1-9]?\d)(?: ?%| por ciento)?$"""
    )

    private val politePrefixes = listOf(
        "me puedes por favor ", "puedes por favor ", "me podrias ", "me puedes ",
        "podrias ", "puedes ", "quiero que ", "quisiera que ", "necesito que ",
        "me gustaria que ", "por favor "
    )
    private val politeSuffixes = listOf(" por favor", " porfa", " si puedes")

    fun route(input: String): AssistantCommand {
        var command = normalize(input).removePrefix("jarvis ").trim()
        val prefix = politePrefixes.firstOrNull(command::startsWith)
        if (prefix != null) command = command.removePrefix(prefix).trim()
        val suffix = politeSuffixes.firstOrNull(command::endsWith)
        if (suffix != null) command = command.removeSuffix(suffix).trim()
        val brightness = brightnessPattern.matchEntire(command)?.groupValues?.getOrNull(1)?.toIntOrNull()
        return when {
            command in playPhrases || playPhrases.any { phrase ->
                phrase.length > 7 && command.startsWith("$phrase ")
            } -> AssistantCommand.PlayMedia
            command in pausePhrases -> AssistantCommand.PauseMedia
            command in nextPhrases -> AssistantCommand.NextTrack
            command in previousPhrases -> AssistantCommand.PreviousTrack
            command in volumeUpPhrases -> AssistantCommand.VolumeUp
            command in volumeDownPhrases -> AssistantCommand.VolumeDown
            command in brightnessUpPhrases -> AssistantCommand.AdjustScreenBrightness(15)
            command in brightnessDownPhrases -> AssistantCommand.AdjustScreenBrightness(-15)
            command in enableWifiPhrases -> AssistantCommand.EnableWifi
            command in disableWifiPhrases -> AssistantCommand.DisableWifi
            command in enableBatterySaverPhrases -> AssistantCommand.SetBatterySaverEnabled(true)
            command in disableBatterySaverPhrases -> AssistantCommand.SetBatterySaverEnabled(false)
            command in enableAutoRotatePhrases -> AssistantCommand.SetAutoRotateEnabled(true)
            command in disableAutoRotatePhrases -> AssistantCommand.SetAutoRotateEnabled(false)
            command in enableAutoBrightnessPhrases -> AssistantCommand.SetAutoBrightnessEnabled(true)
            command in disableAutoBrightnessPhrases -> AssistantCommand.SetAutoBrightnessEnabled(false)
            command in batteryStatusPhrases -> AssistantCommand.GetBatteryStatus
            brightness != null && brightness in 1..100 -> AssistantCommand.SetScreenBrightness(brightness)
            command.startsWith("abre la app ") -> openApp(command.removePrefix("abre la app "))
            command.startsWith("abre aplicacion ") -> openApp(command.removePrefix("abre aplicacion "))
            command.startsWith("abre ") -> openApp(command.removePrefix("abre "))
            command.startsWith("inicia ") -> openApp(command.removePrefix("inicia "))
            else -> AssistantCommand.Unknown(input)
        }
    }

    private fun openApp(name: String): AssistantCommand =
        name.trim().takeIf(String::isNotBlank)
            ?.let(AssistantCommand::OpenApp)
            ?: AssistantCommand.Unknown(name)

    private fun normalize(input: String): String {
        val withoutAccents = Normalizer.normalize(input, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
        return withoutAccents
            .lowercase(Locale.ROOT)
            .replace(Regex("""[.!¡¿?,;:]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
