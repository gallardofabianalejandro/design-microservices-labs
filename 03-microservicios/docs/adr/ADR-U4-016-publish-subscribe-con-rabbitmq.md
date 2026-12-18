# ADR-U4-016 — Publish/subscribe con RabbitMQ: un evento, varios suscriptores independientes

**Estado:** aceptada (2026-12-18). Concreta ADR-U4-010 (broker elegible) para la unidad 9.

**Contexto.** ordering publica `OrderPlaced` por outbox. Hasta ahora lo consumia un solo servicio (basket, para vaciar el carrito) por Kafka. La unidad 9 pide comunicacion uno-a-muchos: que un servicio pueda sumarse como suscriptor sin que el publicador cambie, y que si un suscriptor cae no pierda mensajes ni frene a los demas.

**Decision.**
1. **Un exchange fanout durable por tipo de evento** (`orders.placed.v1`). El publicador solo declara el exchange; cada suscriptor declara **su propia cola durable** y la enlaza. Agregar un suscriptor no toca a ordering.
2. **Publicacion verificable.** El outbox de ordering publica con confirms, `mandatory` y returns: un mensaje sin cola enlazada o sin ack del broker cuenta como fallo y el relay lo reintenta, no se da por enviado.
3. **Consumo idempotente con Inbox.** Cada suscriptor guarda la marca (consumidor, origen, `ce_id`) **en la misma transaccion** que su efecto; el ACK va despues del commit. Un duplicado no repite el efecto y una caida entre el commit y el ACK solo reentrega un evento ya marcado.
4. **Cola de muertos por suscriptor.** Un mensaje que falla se reintenta 3 veces con espera creciente y despues va a `<cola>.dlq` sin dejar marca, asi no frena la cola. Reprocesarlo es una decision humana.
5. **Broker elegible por propiedad** (`MESSAGING_BROKER=kafka|rabbit`, por defecto kafka). ordering publica a un solo broker a la vez (el relay admite un sink). Con `compose.rabbit.yml` el stack usa RabbitMQ.
6. **Segundo suscriptor: catalog arma el ranking de ventas** (read model, ADR-U4-014) con las lineas de cada pedido. Solo existe en modo rabbit; en modo kafka el endpoint `/api/v1/products/top-sold` responde vacio.

**Alternativas.** Topic exchange con routing por tipo (YAGNI con un solo tipo de evento); un exchange por suscriptor (acopla el publicador a sus consumidores); cola compartida entre servicios (se quitan mensajes entre si, es el patron competing consumers, no pub/sub); Kafka con un consumer group por servicio (equivalente y ya disponible en modo kafka).

**Consecuencias.** El orden entre pedidos distintos no esta garantizado; el ranking es eventualmente consistente. Si ningun suscriptor declaro su cola, el outbox de ordering reintenta hasta agotar intentos (queda `FAILED` y visible). La cola de muertos hay que vigilarla (alerta por mensajes listos).

**Hallazgo al implementarlo.** El sink RabbitMQ del outbox del ecosistema no se registraba con el `RabbitTemplate` de Spring Boot (orden de autoconfiguracion): los eventos quedaban en la tabla sin salir y sin error. Corregido en el ecosistema 2.22.1 con un test de cableado real; hasta entonces cualquier servicio con `jms.rabbit.outbox` estaba afectado.
