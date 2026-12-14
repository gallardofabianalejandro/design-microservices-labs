# SDD-U4-E7 — API gateway

Estado: implementada y probada en local. Requiere ecosistema 2.15.1 o mayor (el parent trae Boot 4.2 y el BOM de Spring Cloud 2026.0.0). Render no cambia. Decision en [ADR-U4-012](adr/ADR-U4-012-api-gateway-spring-cloud-gateway-webmvc.md).

## 1. Problema
nginx tenia una regla por servicio y ninguna politica comun: un token invalido llegaba hasta el servicio, el checkout no tenia limite por usuario y cuando un servicio caia cada cliente veia un error distinto.

## 2. Alcance
- **gateway-service** nuevo: rutas, JWT, limite por usuario, circuito por servicio, cabeceras de trazabilidad.
- nginx pasa a servir solo la SPA y reenviar `/api` y `/.well-known`.
- Fuera de alcance: BFF/agregacion, GraphQL, gRPC (etapa 8), registro de servicios, autenticacion de cliente a cliente.

## 3. Rutas
| Ruta | Destino | X-Upstream |
|---|---|---|
| POST /api/v1/orders (con limite) | ordering | ordering-service |
| /api/v1/products/** | catalog | catalog-service |
| /api/v1/cart/** | basket | basket-service |
| /api/v1/orders/** | ordering | ordering-service |
| /api/auth/**, /.well-known/** | identity (monolito) | identity |
| POST/GET /graphql (JWT, sin limite por usuario, timeout `BFF_TIMEOUT` 8s; /graphiql no se expone) | bff (`BFF_URL`) | bff-service |

## 4. Reglas
Sin token o vencido en /api/v1/**: 401 problem+json del gateway. En rutas publicas se ignora el Authorization. POST /orders: 30 por minuto por usuario, luego 429 con Retry-After. Servicio caido o lento: 503 UPSTREAM_UNAVAILABLE en esa ruta, el resto sigue. Las respuestas 5xx que un servicio da a proposito pasan tal cual y no abren el circuito.

## 5. Pruebas
| Nivel | Que prueba |
|---|---|
| gateway | rutas al upstream correcto, 401, publicas, limite (N+1 da 429, otro usuario no, otra ruta no), circuito y timeout, 5xx de negocio que pasa y no abre el circuito, X-Request-Id sin duplicar, cambio de CATALOG_URL |
| e2e compose | cada ruta con su X-Upstream, 401 del gateway, 429 por usuario, catalogo caido (503 y el resto sigue) y todas las pruebas de las etapas anteriores atravesando el gateway |
| Playwright / k6 | los de siempre por el borde; el p95 no empeora de forma apreciable |
