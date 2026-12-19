# Hoja de ruta

## Alpha 0.2 — Capacidades locales básicas

- [x] Base Android Kotlin / Compose.
- [x] Router determinista español.
- [x] Reproducción, pausa, siguiente y anterior vía MediaSession.
- [x] Cambio de volumen multimedia.
- [x] Apertura de aplicaciones mediante sus etiquetas visibles.
- [x] Pantalla de permisos de acceso multimedia.
- [x] Estado y solicitud de permiso Shizuku.
- [x] Registro de VoiceInteractionService (gesto del asistente).
- [x] Pulsar-para-hablar con reconocimiento local del sistema.
- [x] Voz de respuesta solo con TTS español offline instalado.
- [x] Descarga local y runtime CPU de Gemma 4 E2B-it como principal, con Qwen3 0.6B INT4 como alternativa.
- [x] UserService Binder/AIDL de diagnóstico para Shizuku.
- [x] Operaciones Shizuku de brillo, brillo automático, ahorro de batería y rotación implementadas en la capa de servicio.
- [x] Prototipo de servicio KWS local iniciado por el usuario, con notificación visible.
- [x] Recurso BPE «jarvis» versionado y validado contra el tokenizador fijado en CI.
- [x] CI y APK alpha03 con servicio KWS y controles de activación.
- [x] Aislar Sherpa-ONNX en proceso Android separado y mostrar diagnósticos del cierre.
- [x] Persistir diagnóstico entre reinicios y distinguir salida del proceso principal y del servicio de voz.
- [x] Respuestas deterministas para saludos y consulta de capacidades; prompt español reforzado para Qwen.
- [x] Selector Gemma 4 E2B-it / Qwen3 0.6B, descarga verificada de Gemma y liberación del motor anterior antes de cambiar.
- [x] Reenviar las peticiones de voz no reconocidas por el router al núcleo conversacional local mediante broadcast correlacionado; pendiente validación física y casos de proceso principal ausente.
- [ ] Probar MediaSession con SimpMusic y reproductores secundarios.
- [ ] Medir RAM, latencia, batería y térmicas de Gemma 4 E2B-it y Qwen3 en el A55.

## Alpha 0.3 — Validación de voz residente

- [ ] Validar frase «Jarvis» con voz del usuario, sin «Hey».
- [ ] Medir falsas activaciones con TV, música, conversación y ruido ambiente.
- [ ] Probar reconocimiento local español tras activar wake word.
- [ ] Pruebas con pantalla apagada, bloqueo, Doze y ahorro de batería.
- [ ] Medir consumo inactivo, CPU, RAM y temperatura.
- [ ] Probar recuperación tras cierre de proceso y reboot.
- [ ] Determinar si VoiceInteractionService y el servicio visible son la mejor combinación en One UI 9.

## Alpha 0.4 — Habilidades y herramientas del modelo

- [ ] Registro tipado de habilidades.
- [ ] Tool calling manual con allowlist.
- [ ] El modelo propone una acción; JARVIS valida permisos y parámetros antes de ejecutar.
- [ ] Confirmación para acciones sensibles.
- [ ] Historial de ejecución y verificación posterior.

## Alpha 0.5 — Shizuku y automatización

- [x] Shizuku binder lifecycle y recuperación de estado.
- [x] UserService remoto de diagnóstico con métodos AIDL tipados.
- [x] Operaciones ADB allowlisted por AIDL y argumentos fijos: Wi-Fi, brillo manual/relativo, brillo automático, ahorro de batería y rotación automática.
- [ ] Validar las operaciones Shizuku en el Galaxy A55 / One UI.
- [ ] Rutinas y acciones encadenadas.
- [ ] AccessibilityService solo para flujos sin APIs públicas.

## Alpha 0.6 — Memoria local

- [x] Base de grafo local con nodos, relaciones, evidencia, confianza y deduplicación.
- [x] Captura experimental de afirmaciones explícitas de mensajes del usuario con el modelo local y respaldo heurístico.
- [x] Panel independiente de mapa, pausa de captura y borrado selectivo/total.
- [ ] Validar precisión de extracción con conversaciones reales y ajustar falsos positivos.
- [ ] Añadir edición/confirmación de hechos y relaciones.
- [ ] Evaluar búsqueda semántica local y consolidación entre conversaciones.
- [ ] Exportación/backup local opcional.

## Criterios de entrega

Cada capacidad deberá tener permiso documentado, ruta offline cuando aplique, estado de error y recuperación, pruebas automatizadas donde sea posible, y verificación física en el Galaxy A55. Ninguna función se considera lista solo por compilar.
