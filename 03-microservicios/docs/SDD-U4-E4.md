# SDD-U4-E4 — Los pedidos pasan a ordering-service

Estado: implementado y probado en local (Docker Compose). Render no cambia.

## 1. Problema
Tras la etapa 3 el monolito de `03` solo conservaba usuarios y pedidos. Los pedidos ya hablaban con el carrito por HTTP, así que son el siguiente corte natural: ordering-service con su base, y el monolito queda con identidad (E5 lo convierte en identity-service).

## 2. Alcance
- `ordering-service` nuevo, **generado con el archetype 2.9.0** (opción `jwt-resource`, primer uso real): base `ordering`, rol `ordering_svc`, `idempotency_keys` propia.
- Se mueve el módulo `ordering` del monolito sin cambiar contrato (`/api/v1/orders`): checkout idempotente, listado y detalle.
- Monolito: sin ordering (V8 elimina el schema); queda solo identity.
- Borde: `/api/v1/orders` → ordering-service.

## 3. Diseño
| Pieza | Decisión |
|---|---|
| Usuario | sale del `sub` del token (validado localmente); no hay llamada a identity |
| Carrito | puerto `CartClient` + adaptador HTTP a basket-service (igual que en E3); token reenviado |
| Idempotencia | clave determinística + tabla `idempotency_keys` en la base de ordering, misma transacción que el pedido |
| Datos | Flyway V1 propio (schema `ordering`, `shop_order`, `order_item`; `idempotency_keys` en public) |
| Contrato | `openapi/ordering.yaml` + `OpenApiContractTest` |

## 4. Reutilización (regla del proyecto)
Con este tercer servicio se extrajo al ecosistema lo repetido en los tres anteriores: `ProblemFactory`, `@ApiV1` y `ApiV1ExceptionHandler` pasaron al starter de errores (PR #65). Los servicios del lab adoptan el starter cuando exista su release.

## 5. Pruebas
| Nivel | Qué prueba |
|---|---|
| ordering-service (54) | dominio, caso de uso (12), adaptador del carrito contra HTTP real (8), JPA con Testcontainers, JWT real (sin token, vencido, secreto ajeno), flujo completo con carrito simulado (idempotencia, 503 con basket caído, pedido ajeno 404), contrato OpenAPI, reinicio de la aplicación |
| Monolito (58) | solo identity: casos de uso, API de auth, ModularityTest y schemas |
| e2e (13 + 1 omitido) | mismos escenarios de E3, ahora contra ordering-service; "el resto de la API sigue en el monolito" usa `/api/auth/me` |
| Playwright lab 1 | 14/14 por el borde |
| k6 carrito | p95 del PUT 158 ms, 0 % de errores (una primera corrida en frío dio 485 ms; se repitió) |
