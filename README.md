# JARVIS

**Asistente personal local para Android.**

JARVIS está diseñado para vivir en el Samsung Galaxy A55. Su objetivo es comprender instrucciones en lenguaje natural, conversar offline y ejecutar acciones verificables mediante capacidades Android explícitas.

## Principios

- Local-first: voz, razonamiento y memoria deben funcionar sin cuenta ni IA en la nube.
- Acciones deterministas primero: las órdenes conocidas usan habilidades nativas rápidas; el modelo local atiende conversación y solicitudes ambiguas.
- Android nativo primero: usar APIs oficiales antes de pedir privilegios adicionales.
- Shizuku opcional: únicamente para operaciones que realmente necesiten identidad ADB.
- Seguro y verificable: el modelo no recibe una consola libre ni puede inventar que una acción se completó.
- Eficiencia: detección de palabra de activación ligera; cargar el LLM solo cuando se necesita.

## Dispositivo objetivo

- Samsung Galaxy A55 (SM-A556E), 8 GB RAM.
- Android 17 / One UI 9 como dispositivo de prueba.
- compileSdk y targetSdk iniciales: Android 15 / API 35 estable.
- minSdk: 26.

El teléfono objetivo es Android 17. Esta alpha utiliza APIs compatibles con el SDK estable para compilar; las restricciones específicas de Android 17 y One UI se validan físicamente antes de dar por estable la escucha residente.

## Qué incluye esta alpha

- Aplicación Android nativa con Jetpack Compose.
- Router determinista en español para música, volumen y apertura de aplicaciones.
- Control multimedia mediante MediaSession y NotificationListenerService.
- Reconocimiento de voz pulsar-para-hablar mediante el reconocedor local de Android, cuando está disponible.
- Síntesis de voz con una voz española instalada que no requiera red.
- Registro como asistente Android mediante VoiceInteractionService.
- Estado, permiso y UserService Binder/AIDL tipado para Shizuku. Incluye operaciones allowlisted para activar/desactivar Wi-Fi, fijar brillo, controlar brillo automático, ahorro de batería y rotación automática; no acepta comandos libres y requiere una identidad shell/root.
- Descarga bajo demanda y carga CPU de Gemma 4 E2B-it como modelo principal, con Qwen3 0.6B INT4 como alternativa, mediante LiteRT-LM.
- Prototipo de palabra de activación «Jarvis» con Sherpa-ONNX, reconocimiento local de la orden y servicio de micrófono en primer plano con notificación visible.

## Límites importantes

- La detección «Jarvis» requiere descargar una vez el pequeño modelo KWS español y activar manualmente el servicio desde la app. No se inicia ocultamente ni después de reiniciar el teléfono.
- El reconocimiento de la orden posterior depende de que Android tenga un reconocedor offline configurado para español.
- La calidad del wake word, el consumo de batería, los falsos positivos y la continuidad con pantalla apagada todavía deben medirse en el Galaxy A55. La evaluación publicada del modelo KWS es pequeña, no una garantía para el acento panameño.
- El servicio puede verse afectado por permisos, Doze, ahorro de batería, restricciones de micrófono de Android 17 y políticas de One UI.
- El modelo local ofrece conversación. Todavía no recibe autorización para ejecutar herramientas; las acciones del teléfono pasan por el router y las habilidades deterministas.
- La operación Wi-Fi vía Shizuku solo está disponible desde el campo de órdenes o pulsar-para-hablar mientras el UserService esté conectado. La escucha continua todavía no ejecuta esta habilidad. Su compatibilidad debe validarse en el A55.

## Modelos locales

**Conversación:** Gemma 4 E2B-it como modelo principal y Qwen3 0.6B INT4 como alternativa ligera. Ambos se descargan bajo demanda, se ejecutan localmente mediante LiteRT-LM en CPU y no se empaquetan en el APK.

**Wake word:** Spanish Zipformer KWS de aproximadamente 3.3M parámetros, FP32, ejecutado mediante Sherpa-ONNX a 16 kHz mono. El vocabulario BPE de «jarvis» se guarda como recurso versionado de la app y CI lo compara con un bpe.model fijado y validado por SHA-256. Los pesos se descargan a almacenamiento privado de la app.

Las primeras descargas requieren internet. Después, el motor conversacional y el detector KWS funcionan localmente. El reconocedor posterior usa el modelo offline que haya instalado Android.

## Build

Requisitos: JDK 17 o 21, Android SDK Platform 35 y Build Tools 35.0.0.

Build normal:

    ./gradlew --no-daemon testDebugUnitTest assembleDebug

Solo cuando cambies o regeneres la palabra de activación necesitas Python 3 y sentencepiece 0.2.1:

    python3 -m pip install sentencepiece==0.2.1
    python3 scripts/generate_wake_word_keywords.py

El recurso BPE ya está incluido en el repositorio, así que un build normal no depende de ejecutar Python. GitHub Actions valida que el archivo versionado coincida con el tokenizador BPE fijado, ejecuta los tests y publica el APK de depuración en cada build correcto.

## Memoria local · alpha25 experimental

- Panel independiente «Mapa de conocimiento», con Abraham como nodo central y ramas para proyectos, intereses, objetivos, preferencias, hechos declarados y temas relacionados.
- El extractor analiza el mensaje del usuario, no la respuesta del modelo. Usa el modelo local cuando está cargado y un conjunto conservador de reglas como respaldo.
- Cada rama conserva evidencia textual, fecha, confianza y número de menciones. Se pueden eliminar nodos, pausar la captura o borrar el mapa completo.
- El archivo `knowledge-graph.json` se guarda mediante `AtomicFile` en el almacenamiento privado de la aplicación. No se usa una base de datos en la nube ni se añade una dependencia de Room.
- La captura automática es experimental: solo toma afirmaciones explícitas, excluye categorías sensibles y no debe tratar una pregunta o hipótesis como un hecho personal.

La escucha «Jarvis» ahora reenvía las peticiones que no coinciden con una habilidad al núcleo conversacional de la actividad principal mediante un broadcast interno con identificador de solicitud. El proceso de voz espera la respuesta y la reproduce con su TTS local. Esta integración necesita que el proceso principal de JARVIS permanezca disponible; si no contesta dentro del límite, el servicio informa el fallo y reanuda el detector. **Esto no declara resuelto el cierre de la activación por voz**: Sherpa-ONNX, AudioRecord y SpeechRecognizer aún deben validarse físicamente en el A55.

## Rama activa

Desarrollo en feature/alpha25-cognitive-memory, basada en feature/android-foundation. La rama main se mantiene intacta hasta que la alpha compile y pase revisión.

## Licencia

La licencia del proyecto aún no está decidida. Los modelos y dependencias conservan sus propias licencias.


## Interfaz y diagnóstico alpha05

La pantalla principal usa un hilo de chat y un cajón lateral para herramientas. Las superficies tienen un acabado acrílico translúcido inspirado en Liquid Glass, adaptado a Jetpack Compose y Android. La escucha continua conserva los errores de inicialización en el estado visible y en una notificación descartable para que un fallo del detector no desaparezca sin explicación.


## Alpha 0.4.0-alpha06

- Aislamiento del detector Sherpa-ONNX en un proceso Android independiente para proteger la interfaz de cierres nativos.
- Monitor de estado mientras JARVIS está visible y consulta del motivo de salida disponible en Android 11 o superior.
- Limpieza del ciclo de vida de SpeechRecognizer: resultados tardíos de una sesión cancelada no pueden contaminar una sesión nueva.
- Micrófono pulsar-para-hablar cancelado al abandonar la actividad.
- Menú lateral con acción «Nueva conversación» y controles con descripciones accesibles.
- Pruebas adicionales para espacios, puntuación y límites de la lista permitida de comandos.


## Alpha 0.4.0-alpha07

- El diagnóstico de activación se conserva entre aperturas y distingue cierres del proceso principal y del proceso `:wakeword`.
- Cuando Android reporta el motivo de salida, JARVIS incluye tipo de proceso, código de salida, memoria PSS/RSS y disponibilidad de traza.
- Qwen recibe instrucciones más estrictas de español natural, capacidades reales y estilo breve; se reduce la temperatura.
- Saludos y preguntas básicas sobre capacidades se responden determinísticamente para evitar errores de fluidez del modelo pequeño.
- El modelo no recibe nuevas herramientas ni permisos.


## Alpha 0.4.0-alpha08 · modelos locales

- Gemma 4 E2B-it es el modelo principal seleccionado por defecto.
- Qwen3 0.6B INT4 se conserva como opción ligera y su descarga existente se reutiliza.
- El usuario elige el modelo desde Herramientas; Gemma se descarga solo bajo demanda.
- Se valida el SHA-256 de Gemma antes de aceptar el archivo final.
- Solo se mantiene un motor LiteRT-LM cargado a la vez.
- LiteRT-LM Android actualizado a 0.21.0. Ambos modelos se inician en CPU para la primera validación del A55.
- Gemma E2B tiene un requisito recomendado de 8 GB de memoria de dispositivo; el A55 está en el umbral mínimo y requiere pruebas físicas de memoria y temperatura.


## JARVIS 0.4.0-alpha22

- Se restaura la detección de salidas tanto del proceso principal como del proceso secundario `:wakeword`, asociadas al intento de activación más reciente.
- El diagnóstico identifica explícitamente el proceso que terminó para distinguir un cierre de la interfaz de un fallo del detector.
- Pruebas unitarias para clasificar el proceso principal, el servicio de activación y procesos ajenos.
- CI verifica la firma del APK y publica en el resumen el SHA-256 del archivo y la huella SHA-256 del certificado.
- La firma estable sigue siendo opcional mientras no se configure el secreto privado `JARVIS_DEBUG_KEYSTORE_BASE64`. Consulta [la guía de firma de depuración](docs/ANDROID_DEBUG_SIGNING.md).


## JARVIS 0.4.0-alpha23

- El servicio de palabra de activación mantiene su creación ligera y se promueve a primer plano antes de inicializar TextToSpeech y los componentes auxiliares.
- La inicialización de dependencias ahora queda dentro del manejo de errores del arranque, con registro explícito de las etapas.
- El cierre del servicio libera TextToSpeech solo si llegó a inicializarse.
- La compilación valida el nuevo orden, pero la estabilidad de micrófono y Sherpa-ONNX todavía requiere una prueba real en el Galaxy A55.


## JARVIS 0.4.0-alpha24 · auditoría y endurecimiento

- Se redujo el arranque del servicio de activación: al iniciar solo prepara el repositorio del detector; las habilidades Android y TextToSpeech se inicializan después de detectar «Jarvis».
- Los diagnósticos clasifican también los fallos genéricos de preparación y conservan el mensaje original al consultar las salidas de proceso.
- La lectura del brillo ahora aplica el timeout antes de consumir la salida del comando; si no puede leer el valor actual, no aplica un brillo estimado.
- Se añadieron pruebas para la clasificación de errores del servicio.
- CI ejecuta pruebas unitarias, Android Lint y compilación.
- La validación de micrófono, Sherpa-ONNX, SpeechRecognizer y políticas de One UI sigue requiriendo una prueba física en el Galaxy A55.
