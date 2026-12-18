# ADR-0002: Runtime de IA local

- Estado: Aceptado para prototipo
- Fecha: 2026-12-17

## Contexto

JARVIS debe funcionar offline en el Galaxy A55 sin mantener un servidor externo. El dispositivo dispone de 8 GB RAM y el LLM no debe monopolizar CPU/GPU mientras escucha la palabra de activación.

## Decisión

Usar LiteRT-LM Android con Qwen3 0.6B INT4 como primer candidato. Cargar el modelo bajo demanda y comenzar con backend CPU. El archivo de modelo se descarga por separado y queda en el almacenamiento privado de la app.

## Consecuencias

- La descarga inicial requiere internet y unos 328 MiB de espacio.
- El APK permanece pequeño.
- La conversación funciona localmente después de descargar el modelo.
- Las órdenes conocidas siguen por el router determinista y no necesitan cargar el LLM.
- La calidad y rendimiento deben medirse en el dispositivo físico antes de decidir si se mantiene el modelo.
- El LLM no puede ejecutar comandos arbitrarios ni herramientas sin validación.
