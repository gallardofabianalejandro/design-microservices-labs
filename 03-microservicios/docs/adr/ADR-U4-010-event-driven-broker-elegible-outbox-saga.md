# ADR-U4-010 — Camino a event-driven: broker elegible, outbox transaccional, saga orquestada

**Estado:** aceptada como dirección (2026-12-13); se implementa en la unidad 11. Amplía ADR-U4-006.

**Contexto.** El checkout reparte la operación por HTTP y el DELETE del carrito después del commit es best-effort: si el proceso cae entre el commit y el DELETE, nada vuelve a vaciarlo. El trabajo final incluye pagos y stock, que piden idempotencia fuerte, estados y compensaciones.

**Decisión.**
1. **Broker elegible en el template.** El archetype ya ofrece `kafka`, `rabbitmq` y `pubsub`; se agrega una capacidad `outbox` neutral al broker (ADR-016/017 del ecosistema) y el servicio elige el destino por propiedad. Lab: Kafka (KRaft) y RabbitMQ en compose; Pub/Sub para GCP (topics y DLQ en Terraform, no desde la app).
2. **Outbox transaccional** en la base de cada servicio, escrito en la misma transacción que el cambio de estado; relay por polling con `FOR UPDATE SKIP LOCKED`. Sin dual-write ni 2PC. CDC (Debezium) solo si aparece volumen real.
3. **Eventos**: CloudEvents 1.0, `type` versionado (`com.eshop.ordering.order.placed.v1`), JSON Schema, cambios solo aditivos. El evento de dominio es un record puro; el mapeo vive en `infrastructure/messaging`. Clave de partición: usuario/agregado.
4. **Consumidores**: at-least-once, dedupe por `eventId` (no por offset) en la misma transacción que el efecto, reintentos acotados y DLQ.
5. **Saga orquestada** para checkout con pago y stock: ordering orquesta con estados explícitos del pedido (`PENDING → STOCK_RESERVED → PAID → CONFIRMED | CANCELLED`) y compensaciones. Coreografía solo para avisos sin compensación. No se agrega `status` al dominio hasta que existan pago y stock.
6. **Idempotencia**: el store del ecosistema guarda clave + huella + resultado + estado; `@Idempotent` HTTP solo cuando exista el segundo POST no repetible (pagos).
7. **Congelado**: `clearAfterOrder`, `clearIfStillTheSame`, `CartClient.clear` y el DELETE con If-Match no se endurecen ni se extraen: se borran con `OrderPlaced`.

**Alternativas.** Publicar tras el commit sin outbox (el mismo bug con otro transporte); Debezium desde el día uno; coreografía pura para el pago.

**Consecuencias.** El contrato HTTP del checkout no cambia; el vaciado del carrito pasa a consistencia eventual garantizada.
