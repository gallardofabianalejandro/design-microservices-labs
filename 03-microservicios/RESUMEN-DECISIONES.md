# Unidad 4 — Microservicios: decisiones y estado

Curso: Design Microservices Architecture with Patterns & Principles (clases 35–70). Código en `codigo/`; documentos en `docs/`.

## Hoja de ruta
| Etapa | Contenido | Estado |
|---|---|---|
| **E1** | catalog-service con base propia + borde nginx (strangler, rollback) | **Hecha** (local, compose) |
| **E2** | basket → catalog por @HttpExchange; timeouts, reintentos en GET, circuit breaker, trazas distribuidas; `httpclient` y `resilience` arreglados en el ecosistema; baja del seed duplicado | **Hecha** (local, compose) |
| **E3** | basket-service; checkout repartido (pedido primero, vaciar carrito después, reintento idempotente); opción `jwt-resource` del archetype | **Hecha** (local, compose) |
| **E4** | ordering-service (generado con el archetype `jwt-resource`); el monolito queda solo con identity | **Hecha** (local, compose) |
| **E5** | identity firma RS256 y publica JWKS; los servicios validan con la clave pública | **Hecha** (local, compose) |
| **E6** | Eventos: ordering publica `OrderPlaced` por outbox transaccional a Kafka; basket lo consume (idempotente) y vacía el carrito. Reemplaza el DELETE por HTTP | **Hecha** (local, compose) |
| **E6b** | Pagos y stock: stock-service y payment-service nuevos; el checkout es una saga orquestada (reservar, cobrar, confirmar con pivote, compensaciones). Pedido PENDING -> CONFIRMED/REJECTED | **Hecha** (local, compose) |
| **E7** | API gateway: gateway-service (Spring Cloud Gateway WebMVC) detrás de nginx; token en el borde, límite por usuario en el checkout, circuito por servicio, X-Upstream / X-Request-Id. Discovery por DNS (sin registro) | **Hecha** (local, compose) |
| **E8** | BFF con GraphQL de lectura (bff-service, detras del gateway) y gRPC entre ordering y stock elegible con app.clients.stock.transport. Starters graphql/grpc y capacidades del archetype en el ecosistema 2.17.0. REST sigue por defecto (medido con k6) | **Hecha** (local, compose) |
| E7 | API gateway (Spring Cloud Gateway) detrás de nginx; discovery como ADR | Pendiente |
| E8 | BFF y aggregator, GraphQL, gRPC | Pendiente (se activa con un cliente que lo necesite) |

## E3b: errores compartidos en el ecosistema
Los cuatro servicios usan `ProblemFactory`, `@ApiV1` y `ApiV1ExceptionHandler` del starter de errores (ecosistema 2.10.0) y borraron sus copias. Medido: catalog 46, basket 68, ordering 54 y monolito 58 tests; e2e 13/0 fallos y Playwright 14/14. El monolito respondía 422 en validación (handler global del starter); el contrato decía 400 y se corrigió.

## Etapa 11 en una mirada (unidad 10)
| Pregunta | Decision | Donde |
|---|---|---|
| Como se cachea con varias instancias? | L1 Caffeine local + L2 Redis compartido; invalida el pub/sub de Redis | ADR-U4-017 |
| Que tan vieja puede ser una lectura? | Hasta `local-ttl` (30 s) si se pierde un aviso; normalmente segundos | ADR-U4-017 |
| Esta encendida? | No por defecto; `compose.hybrid.yml` la enciende con dos instancias de catalog | ADR-U4-017 |
| Quien cambia un precio? | `PUT /api/v1/products/{id}/price`, solo ADMIN (403 para el resto) | ADR-U4-017 |
| Que se probo | `task e2e-hybrid` 3 de 3; k6 sin diferencia atribuible (ruido de la maquina), dicho en el ADR | ADR-U4-017 |
| Hallazgo | Spring Data Redis 4.x escribe en segundo plano: un evict podia no verse; el starter usa escrituras inmediatas | ecosistema 2.25.0 |

## Etapa 10 en una mirada (unidad 9)
| Pregunta | Decision | Donde |
|---|---|---|
| Como se entera mas de un servicio de un pedido? | Exchange fanout `orders.placed.v1`; cada suscriptor con su cola, su cola de muertos y su Inbox | ADR-U4-016 |
| Con que broker? | Elegible: `MESSAGING_BROKER=kafka\|rabbit` (kafka por defecto); `compose.rabbit.yml` | ADR-U4-010, ADR-U4-016 |
| Segundo suscriptor | catalog arma el ranking de ventas (`/api/v1/products/top-sold`) | ADR-U4-014 |
| Como escala ordering? | Dos instancias con failover; el estado vive en la base con lease | ADR-U4-015 |
| Que se probo | `task e2e-rabbit` 4 de 4 y `task e2e-ha` 1 de 1 sobre el stack real | docs/UNIDAD-9-RESUMEN.md |

## Etapa 6 en una mirada
- **Qué cambia:** ordering guarda el pedido y el evento `OrderPlaced` en la misma transacción (tabla `outbox_events`); un relay lo publica a Kafka (`orders.placed.v1`, CloudEvents). basket lo consume, deduplica por `ce_id` y vacía el carrito solo si sigue en la versión pedida. Con el broker caído el pedido se crea igual y el carrito se vacía cuando vuelve.
- **Medido:** ordering 45 tests y basket 75 (Kafka real con Testcontainers); e2e 19/0 fallos (incluye Kafka caído durante el checkout); Playwright 14/14.
- **Ecosistema:** outbox-spring-boot-starter (2.14.0), sinks Kafka/RabbitMQ/Pub/Sub, `OutboxEvents` + `EventSpec`, `AbstractJsonKafkaListener`, `KafkaTestSupport` (2.15.1). Detalle en [SDD-U4-E6](docs/SDD-U4-E6.md) y [ADR-U4-010](docs/adr/ADR-U4-010-event-driven-broker-elegible-outbox-saga.md).

## Etapa 4 en una mirada
- **Qué cambió:** los pedidos viven en ordering-service (base `ordering`); el borde manda `/api/v1/orders` ahí. El monolito de `03` es solo identity. ordering-service nació del archetype (`jwt-resource`) y se extrajo al starter de errores lo repetido en tres servicios (E3b).
- **Medido:** e2e 13/14, Playwright 14/14, k6 del carrito p95 158 ms y 0 % de errores.
- **Decisiones:** [ADR-U4-008](docs/adr/ADR-U4-008-ordering-service-y-monolito-solo-identity.md); detalle en [SDD-U4-E4](docs/SDD-U4-E4.md).

## Etapa 3 en una mirada
- **Qué cambió:** el carrito es basket-service (base propia); el checkout del monolito lo lee y lo vacía por HTTP. Con basket caído el checkout responde 503 `BASKET_UNAVAILABLE` sin crear nada; si falla solo el vaciado, el pedido queda y reintentar con la misma clave lo completa.
- **Medido:** carrito por el borde, 20 VUs: p95 del PUT 151 ms, 0 % de errores. Playwright del lab 1: 14/14 por el borde.
- **Decisiones:** [ADR-U4-006](docs/adr/ADR-U4-006-checkout-repartido-con-clave-idempotente.md), [ADR-U4-007](docs/adr/ADR-U4-007-basket-service-dueno-del-carrito.md); detalle en [SDD-U4-E3](docs/SDD-U4-E3.md).
- **Ecosistema:** opción `jwt-resource` del archetype (PR #64, ADR-015 del ecosistema): servicio que solo valida tokens, ya mergeada; sale con el próximo release (aún sin publicar).

## Etapa 2 en una mirada
- **Qué cambió:** agregar al carrito consulta a catalog-service por HTTP (timeouts 1 s/2 s, reintento solo en GET, circuit breaker); con el catálogo caído el alta responde 503 `CATALOG_UNAVAILABLE` con `Retry-After` y el resto de la API sigue. El monolito de `03` ya no tiene catálogo ni Redis.
- **Medido:** agregar al carrito, 20 VUs: mediana 63 ms, p95 160 ms, 0 % de errores. Traza distribuida verificada en Tempo.
- **Decisiones:** [ADR-U4-004](docs/adr/ADR-U4-004-llamada-sincrona-con-resiliencia.md), [ADR-U4-005](docs/adr/ADR-U4-005-monolito-sin-catalogo.md); detalle en [SDD-U4-E2](docs/SDD-U4-E2.md). Ecosistema: ADR-014 (release 2.8.0).
- **Para tener presente:** plantillas y clases base se extraen al ecosistema cuando algo se repite ~3 veces (propuesta E3b).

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
| Cada servicio se protege solo | ~~El secreto HS256 compartido~~ (resuelto en E5: RS256 + JWKS, ADR-U4-009) |

## Hallazgos para el ecosistema (se resuelven en E2/E3)
- `httpclient` usa un `RestClient.builder()` estático: sin `traceparent`, sin timeouts, sin reenviar `Authorization`.
- `resilience` no define beans.
- ~~Falta la opción `jwt-resource` en el archetype~~ (hecha en E3, ver arriba).
