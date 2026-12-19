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

### Entrada, activación y salida de voz

- OnDeviceSpeechInput: pulsar-para-hablar con SpeechRecognizer.createOnDeviceSpeechRecognizer.
- No se permite fallback silencioso a reconocimiento cloud.
- La disponibilidad y el idioma offline dependen del motor de voz del sistema.
- OfflineSpeechOutput: selecciona una voz española instalada que no requiere conexión.
- VoiceInteractionService: permite registrar JARVIS como asistente del sistema y abrir su sesión desde el gesto del asistente.
- WakeWordModelRepository: descarga archivos KWS españoles desde una revisión fijada y copia el vocabulario BPE generado en CI.
- JarvisWakeWordService: servicio de micrófono en primer plano, iniciado manualmente, con notificación persistente y detector Sherpa-ONNX. Se ejecuta en un proceso secundario propio (`android:process=":wakeword"`), de modo que un cierre fatal de JNI no debería derribar la pantalla principal. No declara `android:isolatedProcess`, por lo que comparte la identidad de aplicación; es separación de procesos para tolerancia a fallos, no un sandbox de seguridad. La actividad guarda el momento de activación en preferencias y, tras cualquier reinicio del proceso principal, consulta ApplicationExitInfo tanto para el proceso principal como para `:wakeword`. Conserva el último diagnóstico en preferencias y muestra PSS/RSS, motivo y disponibilidad de traza cuando Android los proporciona. Al detectar «Jarvis», entrega el micrófono al reconocedor local del sistema para una sola orden y luego reanuda el detector.

La escucha continua es un prototipo. No se inicia oculta, no se reactiva por sí sola después de reiniciar y no se considera fiable hasta medir falsos positivos, batería, pantalla apagada, Doze y permisos en el A55. El proceso secundario separado mejora la tolerancia a fallos nativos, pero no crea un sandbox de seguridad ni sustituye la validación física del micrófono/modelo.

En alpha25, los comandos reconocidos siguen usando las habilidades rápidas dentro de `JarvisWakeWordService`. Si el router devuelve `Unknown`, el servicio emite un broadcast explícito y no exportado con un ID de correlación. `MainActivity`, cuando su proceso está vivo, ejecuta la consulta con el `LocalAiEngine` ya cargado y devuelve el texto al servicio; este habla la respuesta y reanuda el detector. El servicio aplica un timeout de 40 segundos y responde con un error si el núcleo no devuelve resultado. Esta ruta evita cargar una segunda instancia de Gemma en el proceso `:wakeword`, pero depende de que el proceso principal esté disponible. La integración aún requiere pruebas físicas y no corrige por sí sola un posible cierre nativo del detector. El servicio conserva checkpoints de la etapa activa (Sherpa-ONNX, AudioRecord, SpeechRecognizer, núcleo conversacional y TTS) para ayudar a correlacionar un cierre con el trabajo que se realizaba.

### Inteligencia local

- Runtime: LiteRT-LM Android 0.21.0.
- Selector local: Gemma 4 E2B-it como modelo principal y Qwen3 0.6B INT4 como alternativa ligera.
- Se carga un único Engine a la vez; al cambiar de variante se cierra el anterior antes de crear el nuevo.
- El bundle Gemma se descarga bajo demanda y se valida por SHA-256 antes de renombrarlo al archivo final.
- Modelo principal: Gemma 4 E2B-it, bundle LiteRT-LM para CPU/GPU; inicio en CPU.
- Modelo alternativo: Qwen3 0.6B INT4, CPU.
- El archivo se descarga a filesDir/models/jarvis, no se empaqueta en el APK.
- La descarga usa una revisión fija de Hugging Face, archivo temporal, comprobación de tamaño y renombrado final.
- El runtime mantiene un Engine y una Conversation serializados con Mutex.
- La instrucción del sistema delimita las capacidades existentes y fuerza respuestas en español natural. Saludos y preguntas frecuentes sobre capacidades se resuelven con respuestas deterministas antes de invocar el modelo.
- El LLM no ejecuta herramientas en esta alpha.

### Memoria personal y mapa de conocimiento

- `KnowledgeCandidateExtractor` combina extracción estructurada del modelo local con reglas explícitas de respaldo.
- El modelo recibe únicamente el mensaje del usuario. Se le exige evidencia literal, afirmaciones explícitas en primera persona y exclusión de información sensible, preguntas, hipótesis y texto citado.
- `KnowledgeGraphMerger` normaliza etiquetas, une menciones repetidas, conserva un máximo de seis evidencias por nodo y construye relaciones hacia el nodo raíz Abraham y temas relacionados.
- `KnowledgeGraphRepository` persiste nodos, aristas, evidencia, confianza y estado de captura con `AtomicFile` en `filesDir/knowledge-graph.json`.
- `KnowledgeMapScreen` es un panel independiente de la conversación; permite pausar la captura, borrar una rama o eliminar todo el mapa.
- La extracción se inicia tras la respuesta conversacional y reutiliza el motor cargado. No inicializa un segundo runtime.
- Una señal ligera de afirmación personal evita invocar el extractor para saludos y preguntas comunes. Las respuestas posteriores reciben hasta 8 recuerdos relevantes por coincidencia léxica con el mensaje actual y un máximo de 1.500 caracteres; el bloque se identifica como referencia histórica, no como instrucción.
- La memoria es experimental. La extracción heurística es deliberadamente limitada y la interpretación del LLM debe revisarse en uso real. El usuario conserva controles de pausa y borrado.

### Habilidades deterministas

- MediaPlaybackSkill: Play/Pause/Next/Previous en una sesión multimedia activa; si no hay sesión, puede abrir el reproductor configurado y deja claro que la música aún no ha empezado.
- AudioVolumeSkill: subir y bajar volumen multimedia.
- AppLaunchSkill: abrir una app a partir de su etiqueta visible.
- Shizuku UserService: operaciones AIDL tipadas para activar/desactivar Wi-Fi, fijar brillo, activar/desactivar brillo automático, ahorro de batería y rotación automática. Exige UID shell/root y nunca acepta texto arbitrario.
- CommandRouter: normaliza español, mayúsculas, puntuación y tildes.

### Multimedia

Se usa MediaSessionManager y MediaController, con acceso del usuario a NotificationListenerService. Shizuku no es necesario para reproducir o pausar un reproductor compatible.

La orden se considera enviada, no confirmada como reproducción real, hasta que se compruebe el estado posterior de la sesión.

### Privilegios

Orden recomendado:

1. APIs públicas de Android.
2. NotificationListenerService y otras integraciones que el usuario autorice.
3. Shizuku para capacidades con identidad ADB.
4. AccessibilityService solo cuando no exista API mejor y el usuario lo habilite expresamente.

Shizuku es opcional y no sustituye los permisos de micrófono, no mantiene JARVIS vivo por sí solo y no proporciona root cuando se inicia por depuración inalámbrica. El UserService usa Binder/AIDL con métodos explícitos para diagnóstico, Wi-Fi, brillo, ahorro de batería y rotación. Valida UID shell/root y no expone ejecución shell arbitraria. Cada operación utiliza ejecutables y argumentos fijos; la respuesta confirma la solicitud enviada, no siempre el estado final del ajuste.

## Seguridad y permisos

- Solicitar permisos solo al activar la función correspondiente.
- Explicar cada acceso especial.
- El servicio de micrófono solo se inicia tras una acción explícita y muestra notificación del sistema.
- Las operaciones destructivas, financieras, de mensajería, seguridad o administración necesitarán confirmación.
- No ejecutar shell arbitrario producido por el modelo.
- Registrar resultado/fracaso de las acciones para poder verificar lo que pasó.

## Pendiente de validar en el A55

- Acierto del wake word «Jarvis» con voz del usuario y ruido ambiente.
- Consumo de batería, CPU y falsos positivos.
- Continuidad con pantalla apagada, bloqueo, Doze y ahorro de batería.
- Recuperación tras matar proceso o reiniciar Android.
- Reconocimiento local español disponible en el firmware.
- Latencia y respuesta del KWS Sherpa-ONNX.
- Rendimiento, memoria, temperatura y TTFT del Qwen3 en CPU.
- Sesiones multimedia de SimpMusic y reproductores secundarios.
- Estado/recuperación del UserService Shizuku en Android 17 / One UI 9.
- Compatibilidad real de activar/desactivar Wi-Fi con shell en el Galaxy A55.

## Toolchain

- AGP 9.5.0; Gradle 9.6.0.
- Kotlin Compose plugin 2.5.0.
- Compose BOM 2024.12.01.
- compileSdk API 35; targetSdk 35; minSdk 26.
- Sherpa-ONNX 1.13.5, LiteRT-LM 0.21.0, Shizuku 13.1.5.
- Dependencias del modelo no se incluyen en el APK.
