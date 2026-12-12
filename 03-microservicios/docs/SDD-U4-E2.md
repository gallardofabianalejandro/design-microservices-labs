# SDD-U4-E2 — El carrito llama al catálogo por red

Estado: implementado y probado en local (Docker Compose). Render no cambia: sigue con el monolito de la unidad 1.

## 1. Problema
Tras la etapa 1 el catálogo es otro servicio, pero el monolito seguía leyendo su propia copia del catálogo (seed duplicado). Mientras haya dos copias pueden diverge. El paso natural del strangler es que **basket pregunte a catalog-service por red** y que el monolito deje de tener catálogo. Esa llamada es el primer punto donde un servicio depende de otro: puede ser lenta, fallar o colgarse, y hay que decidir qué ve el usuario entonces.

## 2. Alcance
- `catalog-service`: nuevo `GET /api/v1/products/{id}` (404 `PRODUCT_NOT_FOUND`, caché por id).
- Monolito (copia en `codigo/monolith`, `01-monolito` no se toca): se elimina el módulo catalog y su schema; basket consulta por un puerto `ProductCatalog`.
- Adaptador HTTP con timeouts, reintento solo en GET, circuit breaker, token del usuario reenviado y trazas distribuidas.
- Fuera de alcance: separar basket (E3), auth entre servicios sin token de usuario (E5).

## 3. Diseño
| Pieza | Decisión |
|---|---|
| Puerto | `ProductCatalog.find(id)` en el dominio de basket; devuelve `CatalogProduct(id, name, price)`, lo mínimo que el carrito copia. Basket no conoce el modelo de catálogo. |
| Adaptador | `@HttpExchange` (`CatalogApi`) + `CatalogHttpAdapter`; traduce 404 a `ProductNotFoundException` y cualquier otra falla a `CatalogUnavailableException`. |
| Timeouts | conexión 1 s, lectura 2 s (`app.infra.httpclient.*`). Un catálogo lento no cuelga la petición del usuario. |
| Reintento | 2 intentos, 100 ms, solo `CatalogUnavailableException`. Es un GET (idempotente); un POST nunca se reintenta así. |
| Circuit breaker | ventana 10, mínimo 5 llamadas, abre al 50 % de fallas, pausa 10 s, 2 llamadas de prueba. No cuenta los 404 (son respuestas válidas). Abierto: responde ya, sin esperar. |
| Respuesta al usuario | catálogo caído: **503 `CATALOG_UNAVAILABLE` con `Retry-After`**. Login, ver carrito, quitar ítems y pedidos siguen funcionando. |
| Token | `relay-authorization=true`: el `Authorization` entrante se reenvía a catalog-service, que lo valida (HS256, etapa 1). |
| Trazas | el `RestClient` sale del `RestClient.Builder` de Boot (necesita `spring-boot-starter-restclient`): propaga `traceparent`; un mismo traceId tiene spans de los dos servicios en Tempo. |
| Datos | `V6` borra el schema `catalog` del monolito (la base `eshop` ya no tiene productos). Rollback: imagen `u1-final` con base nueva (`task rollback`, borra los datos locales). |

## 4. Mejoras al ecosistema (release 2.8.0)
Tres hallazgos de esta etapa se corrigieron en los starters (ver ADR-014 del ecosistema): `httpclient` sin timeouts ni builder de Boot ni reenvío de token; `resilience` sin AspectJ (las anotaciones no arrancaban). Pendiente anotado: el archetype debería incluir `spring-boot-starter-restclient` en la capacidad `httpclient`.

## 5. Pruebas
| Nivel | Qué prueba |
|---|---|
| catalog-service (46) | caso de uso y caché por id, controller 200/404, integración con JWT real, contrato OpenAPI |
| Monolito (119) | casos de uso del carrito con puerto simulado (incluye catálogo caído), **adaptador contra un servidor HTTP real**: mapeo, 404 sin reintento, reintento, circuito que abre y deja de llamar, timeout, token reenviado; ModularityTest y ArchUnit con el módulo ya sin catalog |
| e2e (10) | agregar al carrito con catálogo real, 404, **traza distribuida en Tempo**, catálogo caído → 503 rápido y el resto sigue, circuito abierto → respuesta inmediata, recuperación |
| Playwright lab 1 (14) | la SPA completa funciona sin cambios sobre la nueva arquitectura |
| k6 (carrito, 20 VUs, 30 s) | agregar al carrito (DB + llamada de red): mediana 63 ms, p95 160 ms, 0 % de errores, con trazas encendidas |

## 6. Riesgos y límites
- La llamada está dentro de la transacción de `setQuantity`: la conexión a la base se toma recién al leer el carrito, pero conviene sacarla de la transacción si crece.
- El circuito es por instancia del monolito (no compartido); con varias instancias cada una aprende por su cuenta.
- El token del usuario sirve entre servicios solo mientras todos validen HS256 con el mismo secreto; la salida es la etapa 5.
