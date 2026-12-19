# ADR-0002: Runtime de IA local

- Estado: Aceptado para prototipo
- Fecha original: 2026-12-17
- Enmienda de configuración: 2026-12-19

## Contexto

JARVIS debe funcionar offline en el Galaxy A55 sin mantener un servidor externo. El dispositivo dispone de 8 GB RAM y el LLM no debe monopolizar CPU/GPU mientras escucha la palabra de activación.

## Decisión original

La decisión inicial fue usar LiteRT-LM Android con Qwen3 0.6B INT4, descarga bajo demanda y backend CPU. Ese modelo se conserva como alternativa ligera y compatibilidad con instalaciones de las primeras alphas.

## Configuración vigente tras alpha08

- Runtime: LiteRT-LM Android 0.21.0.
- Modelo principal: Gemma 4 E2B-it, descargado bajo demanda y ejecutado inicialmente en CPU.
- Modelo alternativo: Qwen3 0.6B INT4, conservado en su ruta privada anterior.
- Se mantiene un único motor cargado a la vez. Al cambiar de modelo, se descarga el motor anterior antes de cargar el nuevo.
- Gemma se valida mediante SHA-256 antes de aceptar el archivo.
- El modelo no puede ejecutar acciones del teléfono. Las órdenes conocidas siguen enrutadas a habilidades deterministas con permisos explícitos.

## Consecuencias y límites

- La descarga inicial requiere internet; después, los pesos residen en almacenamiento privado de la app.
- El APK no incluye los modelos.
- Gemma 4 E2B-it es exigente para un dispositivo con 8 GB físicos. Memoria, estabilidad, latencia, temperatura y batería deben medirse en el Galaxy A55.
- Qwen3 0.6B permite una alternativa más ligera, con menor capacidad conversacional.
- La calidad y el rendimiento deben medirse en hardware físico antes de decidir el modelo definitivo.
- El LLM no ejecuta comandos arbitrarios ni herramientas sin una futura capa de autorización y validación.
