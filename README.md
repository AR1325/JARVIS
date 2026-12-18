# JARVIS

**Asistente personal local para Android.**

JARVIS está diseñado para vivir en el Samsung Galaxy A55. Su objetivo es comprender instrucciones en lenguaje natural, conversar offline y ejecutar acciones verificables mediante capacidades Android explícitas.

## Principios

- **Local-first:** voz, razonamiento y memoria deben funcionar sin cuenta ni servicio de IA en la nube.
- **Acciones deterministas primero:** las órdenes conocidas usan habilidades nativas rápidas; el modelo local atiende conversación y solicitudes ambiguas.
- **Android nativo primero:** usar APIs oficiales antes de pedir privilegios adicionales.
- **Shizuku opcional:** únicamente para operaciones que realmente necesiten identidad ADB; nunca debe ser requisito para las funciones básicas.
- **Seguro y verificable:** el modelo no recibe una consola libre ni puede inventar que una acción se completó.
- **Eficiencia:** detección de palabra de activación ligera; cargar el LLM solo cuando se necesita.

## Dispositivo objetivo

- Samsung Galaxy A55 (SM-A556E), 8 GB RAM.
- Android 17 / One UI 9 como dispositivo de prueba.
- compileSdk y targetSdk iniciales: Android 15 / API 35 estable para tener un build reproducible.
- minSdk: 26.

El teléfono objetivo es Android 17. Esta alpha utiliza APIs compatibles con la versión estable del SDK para compilar; las restricciones específicas de Android 17 se validarán físicamente antes de activar la escucha residente.

## Qué incluye esta alpha

- Aplicación Android nativa con Jetpack Compose.
- Router determinista en español para música, volumen y apertura de aplicaciones.
- Control multimedia mediante MediaSession y NotificationListenerService.
- Reconocimiento de voz pulsar-para-hablar, solo mediante el reconocedor local del sistema cuando está disponible.
- Síntesis de voz con una voz española instalada que no requiera red.
- Registro como asistente Android mediante VoiceInteractionService.
- Estado y solicitud de permisos Shizuku.
- Descarga opcional y carga CPU de Qwen3 0.6B INT4 mediante LiteRT-LM.

## Límites que esta alpha declara

- La frase personalizada «Jarvis» todavía no está escuchándose en segundo plano. La app puede registrarse como asistente del sistema, pero falta integrar y validar el detector local de palabra de activación.
- El reconocimiento de voz actual es pulsar-para-hablar y depende de que Android tenga un reconocedor offline configurado para español.
- El modelo local ofrece conversación. Todavía no recibe autorización para ejecutar herramientas; las acciones del teléfono pasan por el router y habilidades deterministas.
- Shizuku se conecta y muestra su estado, pero las habilidades privilegiadas aún no están activadas.
- No se garantiza que Android/Samsung mantenga un servicio de micrófono indefinidamente; la escucha continua requiere pruebas físicas con pantalla apagada, Doze y reinicios.

## Modelo local

La app permite descargar un archivo LiteRT-LM de aproximadamente 328 MiB desde Hugging Face. Usa una revisión fijada del export INT4 de Qwen3 0.6B, cargada por LiteRT-LM en CPU. El modelo no se empaqueta en el APK. Tras la descarga, la conversación no necesita internet.

## Build

Requisitos: JDK 17 o 21, Android SDK Platform 35 y Build Tools 35.0.0.

Comando: `./gradlew --no-daemon testDebugUnitTest assembleDebug`

El APK de depuración se genera en `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions también publica el APK como artefacto al completar correctamente la compilación.

## Rama activa

Desarrollo en `feature/android-foundation`. La rama `main` se mantiene intacta hasta que la alpha compile y pase revisión.

## Licencia

La licencia del proyecto aún no está decidida. Los modelos y dependencias conservan sus propias licencias.
