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
- [x] Descarga local y runtime CPU de Qwen3 0.6B INT4 (integración inicial).
- [ ] CI estable y APK instalable.
- [ ] Probar MediaSession con SimpMusic y reproductores secundarios.
- [ ] Medir RAM, latencia, batería y térmicas del LLM en el A55.

## Alpha 0.3 — Wake word y servicio residente

- [ ] Integrar Sherpa-ONNX KWS con modelo local pequeño.
- [ ] Validar frase «Jarvis» sin «Hey».
- [ ] Integrar micrófono mediante arquitectura compatible con VoiceInteractionService.
- [ ] Diseñar servicio en primer plano con notificación visible y manejo de permisos Android 17.
- [ ] Pruebas con pantalla apagada, bloqueo, Doze, ahorro de batería y reboot.
- [ ] Medir consumo inactivo y falsos positivos en español y ruido ambiente.

## Alpha 0.4 — Habilidades y herramientas del modelo

- [ ] Registro tipado de habilidades.
- [ ] Tool calling manual con allowlist.
- [ ] El modelo propone una acción; JARVIS valida permisos y parámetros antes de ejecutar.
- [ ] Confirmación para acciones sensibles.
- [ ] Historial de ejecución y verificación posterior.

## Alpha 0.5 — Shizuku y automatización

- [ ] Shizuku binder lifecycle y recuperación tras reinicio.
- [ ] Primeras operaciones ADB allowlisted.
- [ ] Rutinas y acciones encadenadas.
- [ ] AccessibilityService solo para flujos sin APIs públicas.

## Alpha 0.6 — Memoria local

- [ ] Room para memoria persistente y preferencias aprobadas.
- [ ] Comandos personalizados.
- [ ] Contexto entre sesiones.
- [ ] Exportación/backup local opcional.

## Criterios de entrega

Cada capacidad deberá tener permiso documentado, ruta offline cuando aplique, estado de error y recuperación, pruebas automatizadas donde sea posible, y verificación física en el Galaxy A55. Ninguna función se considera lista solo por compilar.
