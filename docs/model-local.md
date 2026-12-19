# Modelos locales

## Runtime actual

- Runtime: LiteRT-LM Android 0.21.0.
- Backend inicial: CPU.
- JARVIS mantiene un solo motor cargado a la vez.
- Los pesos se descargan por separado a almacenamiento privado y no se empaquetan en el APK.
- La primera descarga requiere internet; la inferencia posterior se realiza localmente.
- El LLM conversa, pero todavía no tiene autorización para ejecutar habilidades.

## Gemma 4 E2B-it · modelo principal

- Paquete: `litert-community/gemma-4-E2B-it-litert-lm/gemma-4-E2B-it.litertlm`.
- Archivo: `gemma-4-E2B-it.litertlm`.
- Tamaño aproximado mostrado por JARVIS: 2.48 GB.
- Integridad: SHA-256 `3bbd6af6e175fec302cf1a0ebbbf13a0dd15a446215e20abec980042d9f27415`.
- Revisión fijada: `ee5aff3ceb300961612fa38b314dd4ff8dfabea0`.
- Backend de inicio: CPU.
- El Galaxy A55 tiene 8 GB de RAM física, justo en el mínimo recomendado documentado para este bundle. La estabilidad, memoria disponible, latencia, temperatura y consumo deben medirse en el dispositivo.

## Qwen3 0.6B INT4 · alternativa ligera

- Archivo: `Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm`.
- Cuantización: dynamic INT4, bloque 32.
- Tamaño aproximado: 328 MiB.
- Fuente: `litert-community/Qwen3-0.6B`.
- Revisión fijada: `e6bb3e4a1eb3f663153f0c1c12b735d64be657a7`.
- Se conserva la ruta del archivo usado en las primeras alphas para reutilizar una descarga anterior.

## Descarga e integridad

JARVIS descarga los bundles por HTTPS a almacenamiento privado. La descarga usa un archivo temporal, valida respuesta HTTP y tamaño antes de publicar el archivo final. Gemma se valida además con SHA-256 antes de aceptarse. Qwen conserva validación de tamaño; no se declara verificado por hash.

La app no activa automáticamente los componentes de visión/audio del bundle Gemma en esta integración. Los modelos no reciben herramientas ni permisos. Las órdenes conocidas siguen usando el router determinista y las habilidades Android.

## Calidad y límites

Qwen3 0.6B tiene menor coste de memoria, pero capacidad conversacional limitada. Gemma 4 E2B-it es el modelo principal seleccionado en la app; con 8 GB de RAM físicos en el A55 está en un rango exigente y necesita evaluación en el dispositivo real. Ningún rendimiento se considera validado solo porque el APK compile.
