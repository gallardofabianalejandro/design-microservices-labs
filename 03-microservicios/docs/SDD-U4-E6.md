# SDD-U4-E6 — El checkout publica OrderPlaced (outbox + Kafka) y basket vacia el carrito

Estado: en implementacion. Requiere ecosistema 2.14.0 (outbox + KafkaOutboxSink). Render no cambia. (La numeracion del plan original se corre: gateway pasa a E7 y BFF a E8.)

## 1. Problema
El checkout vacia el carrito con un DELETE HTTP despues del commit (ADR-U4-006). Si el proceso cae entre el commit y el DELETE, nada vuelve a vaciarlo, y hay dos caminos de reintento (`clearAfterOrder`, `clearIfStillTheSame`) congelados en ADR-U4-010 hasta tener `OrderPlaced`.

## 2. Alcance
- ordering-service escribe `OrderPlaced` en el **outbox, en la misma transaccion** que el pedido y la clave de idempotencia. Un relay lo publica a Kafka (`orders.placed.v1`, CloudEvents binario, clave = `orderId`).
- basket-service **consume** el evento y vacia el carrito del usuario si sigue en la version que se ordeno; deduplica por `ce_id`.
- Se borran de ordering `CartClient.clear`, `clearAfterOrder`, `clearIfStillTheSame` y sus tests. El DELETE con `If-Match` de basket queda como API publica para el usuario.
- Compose: Kafka (KRaft) como servicio; el broker es configurable (el archetype ya ofrece rabbitmq y pubsub).
- Fuera de alcance: pagos, stock y saga (etapa siguiente); orden global entre eventos.

## 3. Diseno
| Pieza | Decision |
|---|---|
| Evento | `com.eshop.ordering.order.placed.v1`: `orderId`, `userName`, `cartVersion`, `total`, `items` (JSON). Record puro en el dominio; el mapeo vive en `infrastructure/messaging` |
| Escritura | puerto `OrderEvents.orderPlaced(order, cartVersion)`; el adaptador usa `OutboxRecorder` dentro de la transaccion del checkout |
| Idempotencia | el reintento con la misma clave devuelve el pedido ya guardado y **no** vuelve a escribir evento: el evento nacio atomico con el pedido |
| Consumidor | listener Kafka en basket sobre `AbstractIdempotentKafkaListener` (dedupe por `ce_id`); caso de uso `clearCart(user, cartVersion)` ya existente: si la version cambio, no vacia |
| Seguridad | el consumidor no tiene token; llama al caso de uso, no al controller. La autenticidad la da la red interna y los permisos del topic |
| Fallas | broker caido: el pedido se confirma igual y el evento espera en el outbox; consumidor caido: Kafka retiene el evento |

## 4. Consistencia
El vaciado pasa a ser eventualmente consistente pero **garantizado**: no hay ventana entre commit y mensaje. Si el usuario cambia el carrito antes de que llegue el evento, la version no coincide y el carrito nuevo se conserva.

## 5. Pruebas
| Nivel | Que prueba |
|---|---|
| ordering | caso de uso: pedido + evento en la misma transaccion, reintento no duplica, sin llamada HTTP de vaciado; adaptador con PostgreSQL real: la fila de outbox queda con `ce`-id estable |
| basket | listener: evento valido vacia, version distinta no vacia, duplicado (mismo `ce_id`) no repite, mensaje invalido a DLQ |
| e2e (compose con Kafka) | checkout -> carrito vacio (con espera por Awaitility); broker detenido durante el checkout -> pedido creado y carrito se vacia al volver el broker; rollback del pedido no emite evento |
| Playwright / k6 | los de siempre contra el borde; el p95 del checkout no empeora |

## Resultado (2026-12-13)
- ordering 45 tests y basket 75 (Kafka real con Testcontainers); cobertura exigida cumplida.
- e2e en serie con compose + Kafka: 19 pasan, 0 fallan, 1 omitido; incluye Kafka caido durante el checkout (el pedido se crea y el carrito se vacia al volver el broker). Playwright 14/14 por el borde.
- Ecosistema 2.15.1: OutboxEvents/EventSpec, AbstractJsonKafkaListener, error handler por defecto, KafkaTestSupport, dedupe por ce_id en Pub/Sub.
