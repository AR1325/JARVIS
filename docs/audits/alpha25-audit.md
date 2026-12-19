# JARVIS alpha25 · voz conversacional y mapa de conocimiento

## Objetivo

Ampliar alpha24 sin modificar `main`. El trabajo parte de `feature/android-foundation` y vive en `feature/alpha25-cognitive-memory`.

## Cambios incluidos

### Voz y conversación

- Los comandos que reconoce `CommandRouter` siguen ejecutándose en la ruta rápida del servicio de activación.
- Los textos que no corresponden a una habilidad se envían al proceso principal mediante un broadcast interno con ID de correlación.
- `MainActivity` incorpora el texto al chat, utiliza el modelo local que ya tenga cargado y devuelve la respuesta al servicio de micrófono.
- El proceso de voz espera hasta 40 segundos por la respuesta. Si no llega, notifica el fallo por voz y vuelve a la detección.
- El diseño evita cargar una segunda copia del modelo conversacional dentro de `:wakeword`.

**Límite:** el puente depende de que el proceso de la actividad principal esté vivo y tenga registrado el receptor dinámico. Si Android termina ese proceso, la solicitud no llegará al modelo y el servicio agotará el timeout. No se debe considerar reparado el cierre de la activación hasta validar el A55 con Logcat y pruebas repetidas.

### Memoria automática

- El extractor local solo recibe el texto del usuario, no las respuestas del asistente.
- El extractor del LLM exige evidencias literales y afirmaciones explícitas en primera persona. Se prohíbe registrar preguntas, hipótesis, citas y categorías personales sensibles.
- Si el modelo no está cargado o no produce una salida válida, se usa una heurística deliberadamente limitada para proyectos, intereses, objetivos, preferencias y algunos hechos declarados.
- Las etiquetas repetidas se consolidan; cada nodo mantiene confianza, número de menciones y evidencias acotadas.
- El mapa usa un nodo central Abraham, nodos de conocimiento y relaciones con temas relacionados.
- El usuario puede pausar la memoria, eliminar una rama o borrar el mapa completo.
- La persistencia es un JSON atómico dentro del almacenamiento privado de la aplicación. No se añade Room ni servicio de nube.

### Interfaz

- Se incorpora una pantalla independiente «Mapa de conocimiento» accesible desde la barra superior.
- La vista agrupa proyectos, objetivos, intereses, preferencias, datos declarados y temas, con conectores visuales desde Abraham hacia las categorías y sus nodos.
- Cada rama muestra descripción, evidencia, confianza y número de menciones.

## Riesgos y validaciones pendientes

1. La extracción automática necesita pruebas con conversaciones reales para medir falsos positivos y omisiones.
2. El almacenamiento JSON debe probarse con mapas crecientes, cierre abrupto y recuperación desde backup de AtomicFile.
3. El puente de voz necesita probarse con JARVIS en primer plano, en segundo plano, pantalla apagada y proceso principal terminado.
4. Se debe revisar que el TTS de la respuesta no compita con el reinicio de AudioRecord.
5. Se debe validar estabilidad de Sherpa-ONNX, AudioRecord, SpeechRecognizer, permisos de micrófono, Doze y consumo sostenido en el Galaxy A55.
6. Gemma 4 E2B puede consumir memoria significativa en el A55. La extracción reutiliza el runtime cargado, pero agrega una inferencia corta por turno conversacional.

## Criterio de aceptación

- CI: pruebas unitarias, Android Lint, compilación y verificación de firma.
- Dispositivo: al menos 20 ciclos de activación consecutivos, órdenes conocidas, consultas abiertas, devolución de TTS y reanudación del detector, con logs sin cierres de proceso.
- Memoria: comprobar persistencia tras forzar cierre/reinicio, deduplicación, pausa, eliminación individual y borrado total.
- No declarar la activación de voz estable únicamente por un resultado verde de CI.
