# Unidad 4 — Microservicios: decisiones y estado

Curso: Design Microservices Architecture with Patterns & Principles (clases 35–70). Código en `codigo/`; documentos en `docs/`.

## Hoja de ruta
| Etapa | Contenido | Estado |
|---|---|---|
| **E1** | catalog-service con base propia + borde nginx (strangler, rollback) | **Hecha** (local, compose) |
| E2 | basket → catalog por @HttpExchange; timeouts, reintentos en GET, circuit breaker, trazas distribuidas; arreglar `httpclient` y `resilience` del ecosistema; baja del seed duplicado | Siguiente |
| E3 | basket-service; checkout repartido (pedido primero, vaciar carrito después, reintento idempotente); opción `jwt-resource` del archetype | Pendiente |
| E4 | ordering-service | Pendiente |
| E5 | identity-service + RS256/JWKS | Pendiente |
| E6 | API gateway (Spring Cloud Gateway) detrás de nginx; discovery como ADR | Pendiente |
| E7 | BFF y aggregator, GraphQL, gRPC | Pendiente (se activa con un cliente que lo necesite) |

## Etapa 1 en una mirada
- **Qué cambió:** `GET /api/v1/products` lo sirve catalog-service; todo lo demás sigue en el monolito. Con `CATALOG_UPSTREAM=monolith` vuelve atrás.
- **Qué no cambió:** el monolito, Render y su `render.yaml` (la unidad se prueba solo en local).
- **Decisiones:** [ADR-U4-001](docs/adr/ADR-U4-001-borde-nginx-no-gateway.md) borde nginx; [ADR-U4-002](docs/adr/ADR-U4-002-base-propia-y-kernel-copiado.md) base propia, kernel copiado, seed duplicado temporal; [ADR-U4-003](docs/adr/ADR-U4-003-hs256-compartido.md) HS256 compartido con salida a RS256.
- **Diseño y pruebas:** [SDD-U4-E1](docs/SDD-U4-E1.md).

## Qué mejora y qué todavía no
| Mejora | Todavía no |
|---|---|
| El catálogo se despliega y escala solo | Si catalog cae, la pantalla del catálogo falla (el resto sigue) |
| Datos del catálogo aislados (rol sin acceso a la base del monolito) | El seed está duplicado hasta E2 |
| Volver atrás sin tocar código | Un solo nginx es punto único de falla |
| Cada servicio se protege solo | El secreto HS256 compartido permite emitir tokens a quien lo conozca (E5) |

## Hallazgos para el ecosistema (se resuelven en E2/E3)
- `httpclient` usa un `RestClient.builder()` estático: sin `traceparent`, sin timeouts, sin reenviar `Authorization`.
- `resilience` no define beans.
- Falta la opción `jwt-resource` en el archetype (validar sin emitir).
