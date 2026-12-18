# Arquitectura de JARVIS

## Objetivo

JARVIS vive y ejecuta sus capacidades en el Galaxy A55. No requiere la Dell, un servidor doméstico ni inferencia en la nube para el funcionamiento previsto.

## Flujo principal

Entrada de voz/texto → Router → Skill Registry → Adaptador Android → Verificación → Respuesta

Dos caminos:

1. Ruta determinista: los comandos conocidos se convierten en una habilidad concreta sin invocar el LLM.
2. Ruta conversacional: el modelo local responde preguntas y entiende contexto. En esta alpha no puede invocar acciones; esa autorización requerirá una futura capa de herramientas tipadas y confirmación.

El LLM nunca tendrá acceso libre a comandos shell. Solo podrá solicitar habilidades registradas, con argumentos validados y permisos explícitos.

## Módulos actuales

### Entrada y salida de voz

- OnDeviceSpeechInput: pulsar-para-hablar con SpeechRecognizer.createOnDeviceSpeechRecognizer.
- No se permite fallback silencioso a reconocimiento cloud.
- La disponibilidad y el idioma offline dependen del motor de voz del sistema.
- OfflineSpeechOutput: selecciona una voz española instalada que no requiere conexión.
- VoiceInteractionService: permite que el usuario registre JARVIS como asistente del sistema. No implementa todavía la palabra personalizada «Jarvis».

### Inteligencia local

- Runtime: LiteRT-LM Android 0.18.0.
- Modelo candidato inicial: Qwen3 0.6B INT4, CPU.
- El archivo se descarga a filesDir/models/jarvis, no se empaqueta en el APK.
- La descarga usa una revisión fija de Hugging Face, archivo temporal, comprobación de tamaño mínimo y renombrado final.
- El runtime mantiene un Engine y una Conversation serializados con Mutex.
- El LLM no ejecuta herramientas en esta alpha.

### Habilidades deterministas

- MediaPlaybackSkill: Play/Pause/Next/Previous en una sesión multimedia activa.
- AudioVolumeSkill: subir y bajar volumen multimedia.
- AppLaunchSkill: abrir una app a partir de su etiqueta visible.
- CommandRouter: normaliza español, mayúsculas, puntuación y tildes.

### Multimedia

Se usa MediaSessionManager y MediaController, con acceso del usuario a NotificationListenerService. Shizuku no es necesario para reproducir o pausar un reproductor compatible.

La orden se considera enviada, no confirmada como reproducción real, hasta que podamos comprobar el estado posterior de la sesión.

### Privilegios

Orden recomendado:

1. APIs públicas de Android.
2. NotificationListenerService y otras integraciones que el usuario autorice.
3. Shizuku para capacidades con identidad ADB.
4. AccessibilityService solo cuando no exista API mejor y el usuario lo habilite expresamente.

Shizuku es opcional y no sustituye los permisos de micrófono, no mantiene JARVIS vivo por sí solo y no proporciona root cuando se inicia por depuración inalámbrica.

## Seguridad y permisos

- Solicitar permisos solo al activar la función correspondiente.
- Explicar cada acceso especial.
- Nunca capturar audio ocultamente.
- Las operaciones destructivas, financieras, de mensajería, seguridad o administración necesitarán confirmación.
- No ejecutar shell arbitrario producido por el modelo.
- Registrar resultado/fracaso de las acciones para poder verificar lo que pasó.

## Pendiente de validar en el A55

- Wake word «Jarvis» con pantalla apagada.
- Consumo de batería, CPU y falsos positivos.
- Reinicio del servicio tras Doze, cierre de proceso y reboot.
- Reconocimiento local español disponible en el firmware.
- Compatibilidad del detector Sherpa-ONNX y su modelo KWS.
- Rendimiento, memoria, temperatura y TTFT del Qwen3 en CPU.
- Sesiones multimedia de SimpMusic y demás reproductores instalados.
- Estado de Shizuku en Android 17 / One UI 9.

## Toolchain

- AGP 9.5.0; Gradle 9.6.0.
- Kotlin Compose plugin 2.5.0.
- Compose BOM 2026.12.00.
- compileSdk API 37 minor 2; targetSdk 36; minSdk26.
- Dependencias locales de modelo no se incluyen en el APK.
