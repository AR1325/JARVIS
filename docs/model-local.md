# Modelo local inicial

## Qwen3 0.6B INT4

- Runtime: LiteRT-LM Android 0.18.0.
- Backend inicial: CPU.
- Modelo: Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm.
- Cuantización: dynamic INT4, bloque 32.
- Tamaño aproximado: 328 MiB.
- Contexto anunciado: 4096 tokens.
- Fuente: litert-community/Qwen3-0.6B en Hugging Face.
- Revisión fijada: e6bb3e4a1eb3f663153f0c1c12b735d64be657a7.

Se fija una revisión anterior al nuevo export del 31 de octubre de 2026 para evitar la ruta de pesos externos del archivo actual y empezar con una variante compatible con LiteRT-LM 0.18.0 en CPU. No usamos GPU/NPU hasta medir compatibilidad y estabilidad en el Exynos del Galaxy A55.

## Descarga

JARVIS descarga el modelo bajo demanda por HTTPS a su almacenamiento privado. Comprueba respuesta HTTP, tamaño mínimo y tamaño anunciado antes de renombrar el archivo temporal al nombre final. La app no incluye los pesos en el APK.

La primera descarga requiere internet. Una vez descargado, el modelo se carga localmente. Si el archivo no está, JARVIS mantiene las órdenes deterministas disponibles y no intenta inferencia cloud.

## Límites

El modelo de 0.6B es deliberadamente pequeño para un teléfono de 8 GB. Su calidad de conversación, velocidad de respuesta y consumo real aún deben medirse en el A55. En esta alpha se usa para conversación; todavía no tiene autoridad para ejecutar habilidades.


## Calidad conversacional y respuestas deterministas

Qwen3 0.6B INT4 tiene capacidad limitada para seguir instrucciones y producir español fluido. JARVIS usa una instrucción de sistema más estricta y una temperatura menor para reducir respuestas erráticas, pero esto no convierte el modelo en uno de mayor tamaño.

Los saludos básicos y la pregunta «¿qué puedes hacer?» se responden mediante un manejador determinista local. Así no dependen de la generación del modelo. Las preguntas abiertas continúan usando Qwen; su calidad debe evaluarse por separado. El manejador enumera solo las capacidades realmente implementadas y no concede herramientas al modelo.


## Modelos disponibles en alpha08

### Gemma 4 E2B-it — principal recomendado

- Paquete Android oficial: `litert-community/gemma-4-E2B-it-litert-lm/gemma-4-E2B-it.litertlm`.
- Tamaño aproximado mostrado por Hugging Face: 2.48 GB.
- Formato: `.litertlm`, preparado para LiteRT-LM; no usar el GGUF en este motor.
- Integridad: SHA-256 `3bbd6af6e175fec302cf1a0ebbbf13a0dd15a446215e20abec980042d9f27415`.
- CPU XNNPACK y GPU son backends admitidos por el bundle genérico. JARVIS empieza por CPU para priorizar estabilidad.
- La lista de modelos de Google AI Edge Gallery fija 8 GB como mínimo de memoria de dispositivo. El Galaxy A55 con 8 GB físicos está justo en ese mínimo; su rendimiento y estabilidad reales deben medirse.
- El modelo contiene componentes de visión y audio, pero JARVIS no los activa de forma automática en esta primera integración.

### Qwen3 0.6B — alternativa ligera

Se conserva el archivo y la ruta privada de alpha anteriores. No se borra al elegir Gemma y se puede seleccionar para comparar velocidad, memoria y fluidez.

### Gestión de memoria

JARVIS mantiene un solo motor cargado a la vez. Al cambiar entre modelos, cierra primero el motor activo y luego selecciona el siguiente. La descarga de Gemma se inicia solo cuando el usuario la solicita. No se elimina la descarga de Qwen.
