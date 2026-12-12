# Unidad 4 — microservicios (análisis previo, sin código)

## El problema que abre la unidad (clase 34)
El monolito escalado sigue siendo un solo despliegue: todos los módulos se publican juntos y se escalan juntos.

## De dónde partimos
- Módulos `identity`, `catalog`, `basket`, `ordering` con un schema cada uno.
- Se hablan por puertos de entrada: `basket` usa `GetProductUseCase`; `ordering` usa `GetCartUseCase` y `ClearCartUseCase`.
- Un límite de módulo roto rompe el build.

## Qué separar primero
| Candidato | A favor | En contra |
|---|---|---|
| **catalog** (recomendado) | Solo lectura, no depende de nadie, es el de más tráfico y ya tiene caché | `basket` pasa a llamarlo por red |
| identity | Poco acoplado | Cambia la validación de tokens de todos |
| ordering / basket | Es donde está el valor del negocio | Transacción de checkout repartida: necesita eventos u outbox |

## Qué habrá que resolver
- Llamada síncrona `basket` → `catalog`: el puerto de entrada se vuelve un puerto de salida con un adaptador HTTP (starter `httpclient`), con timeout y reintentos (`resilience`).
- Una entrada única para el front (API gateway), unidad 8.
- Base por servicio: el schema ya está separado.

## Actualización (2026-12-11)
El análisis se convirtió en una hoja de ruta por etapas y la etapa 1 está hecha: ver [RESUMEN-DECISIONES.md](RESUMEN-DECISIONES.md) y [docs/SDD-U4-E1.md](docs/SDD-U4-E1.md). Lo que arriba figura como "qué habrá que resolver" se reparte entre E2 (llamada basket→catalog), E3–E4 (checkout repartido) y E6 (gateway).
