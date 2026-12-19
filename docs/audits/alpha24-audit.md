# JARVIS alpha24 · auditoría técnica

## Objetivo

Usar alpha24 como versión de auditoría y corrección, sin añadir capacidades nuevas. El trabajo se realiza sobre `feature/android-foundation`; `main` no forma parte de esta intervención.

## Alcance revisado

- Ciclo de vida de `JarvisWakeWordService`, proceso secundario `:wakeword`, foreground service de micrófono y manejo de errores.
- `AudioRecord`, Sherpa-ONNX, entrega del micrófono al `SpeechRecognizer` local y respuesta mediante TextToSpeech.
- Diagnóstico de cierres con `ApplicationExitInfo`, preferencias y notificaciones.
- Descarga y validación de modelos locales, motor LiteRT-LM y ciclo de vida de conversaciones.
- Enrutador de órdenes en español, habilidades de multimedia, volumen, batería y apertura de aplicaciones.
- Puente AIDL de Shizuku y construcción de comandos fijos.
- Historial de conversaciones, manifiesto Android, configuración Gradle, CI y documentación de arquitectura.

## Hallazgos corregidos en alpha24

### 1. Arranque del servicio de activación con dependencias no esenciales

**Problema:** el servicio creaba el motor TextToSpeech y varias habilidades Android durante el arranque inicial, aunque no eran necesarias para detectar la palabra de activación.

**Corrección:** el arranque prepara únicamente el repositorio del detector. Las habilidades y TextToSpeech se inicializan después de detectar «Jarvis». Esto reduce el trabajo y los componentes presentes en la ruta crítica del servicio.

**Límite:** no demuestra que Sherpa-ONNX o AudioRecord sean estables en el Galaxy A55; esa parte requiere ejecución física.

### 2. Diagnóstico que podía perder el error original

**Problema:** los mensajes genéricos de preparación, como «No pude preparar el servicio de escucha», no estaban incluidos en todas las rutas de clasificación. Al consultar el historial de salidas, podían ser reemplazados por una explicación genérica del cierre.

**Corrección:** se centralizó la clasificación en `WakeWordFailureClassifier` y se añadieron pruebas para errores explícitos y estados normales.

### 3. Timeout ineficaz al leer el brillo

**Problema:** `readIntegerSetting` consumía la salida del proceso antes de llamar a `waitFor(timeout)`. Si la lectura quedaba bloqueada, el timeout nunca llegaba a ejecutarse. Además, ante un fallo de lectura se asumía un brillo intermedio de 128/255.

**Corrección:** se espera primero con límite de tiempo, se destruye el proceso si se excede y no se cambia el brillo cuando no se pudo leer el valor actual.

### 4. Descripción incorrecta del proceso de voz

**Problema:** la documentación llamaba «aislado» al proceso `:wakeword`, aunque el manifiesto solo define `android:process` y no `android:isolatedProcess`.

**Corrección:** se aclaró que es un proceso secundario separado, con identidad normal de la app. Aísla fallos entre procesos, pero no crea un sandbox de permisos ni una frontera de seguridad.

### 5. Documentación desactualizada

**Problema:** la arquitectura indicaba LiteRT-LM 0.18.0 y describía únicamente las operaciones Wi-Fi del UserService. El README, el documento de modelos, el ADR de runtime y la hoja de ruta seguían presentando Qwen3 como modelo principal o no enumeraban las operaciones Shizuku añadidas.

**Corrección:** se alinearon README, arquitectura, documento de modelos y hoja de ruta con LiteRT-LM 0.21.0, Gemma 4 E2B-it como modelo principal, Qwen3 0.6B como alternativa y las operaciones Shizuku realmente implementadas. El ADR conserva la decisión original como antecedente y documenta la enmienda de configuración vigente.

## Controles de calidad de CI

- `testDebugUnitTest`: pruebas unitarias.
- `lintDebug`: análisis estático Android.
- `assembleDebug`: compilación del APK de depuración.
- La verificación de tokens BPE, firma y SHA-256 del APK permanece activa.

El estado real de estos controles debe tomarse del run de GitHub Actions asociado al commit alpha24, no de esta lista de tareas.

## Pendiente de validación física

- Inicio y permanencia del servicio en el Galaxy A55 con Android 17 / One UI 9.
- Inicio real de AudioRecord a 16 kHz, acceso al micrófono y recuperación al detener el servicio.
- Inicialización nativa de Sherpa-ONNX y detección de «Jarvis» con voz panameña.
- Entrega del micrófono al reconocedor offline de Android y retorno al detector.
- Inicio, disponibilidad y finalización de TextToSpeech.
- Pantalla apagada, bloqueo, Doze, ahorro de energía, temperatura y consumo sostenido.
- Comportamiento tras cerrar JARVIS, matar el proceso, reiniciar Android o revocar permisos.
- Operaciones Shizuku en el firmware real del A55.

## Criterio de cierre

Alpha24 solo debe considerarse compilable y estáticamente revisada cuando el run de CI correspondiente termine correctamente. La activación por voz no debe declararse resuelta hasta completar la prueba física en el Galaxy A55 y revisar sus diagnósticos.
