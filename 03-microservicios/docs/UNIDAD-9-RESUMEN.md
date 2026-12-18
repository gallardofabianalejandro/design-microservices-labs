# Unidad 9 — Comunicacion asincrona y arquitectura dirigida por eventos

Mapa del temario (clases 71 a 77) contra lo que hace este laboratorio y donde verlo.

| Clase | Tema | En el laboratorio |
|---|---|---|
| 71-72 | Comunicacion asincrona uno-a-uno y uno-a-muchos | Uno-a-uno: la saga de checkout (ordering manda y espera, ADR-U4-011). Uno-a-muchos: `OrderPlaced` a un exchange fanout con dos suscriptores (ADR-U4-016). |
| 73 | EDA y publish/subscribe | El publicador no conoce a los suscriptores: agregar uno es declarar una cola. Outbox transaccional, entrega al menos una vez, consumidores idempotentes. |
| 74-75 | Diseno y codigo de la arquitectura con EDA y pub/sub | `compose.rabbit.yml`, `OrderEventsRabbitConfig` y `OrderPlacedRabbitListener` en basket y catalog; publicador verificable (confirms, mandatory, returns) en ordering. |
| 76 | Scale Cube y escalado con estado | ADR-U4-015: eje X medido (166 a 335 pet/s), eje Y aplicado, eje Z descartado con motivo; el estado vive en la base con lease. |
| 77 | La base como cuello de botella | ADR-U4-014: cache, consulta por ids sin N+1 y read model de ventas. Replica de lectura evaluada y no implementada (una sola maquina no la mide). |

## Que se probo (stack real, no solo tests de unidad)
- **Pub/sub con RabbitMQ** (`task e2e-rabbit`, 4 de 4): un pedido llega a basket y a catalog; con catalog caido su mensaje espera en la cola y se aplica al volver; el mismo mensaje publicado dos veces cuenta una vez; un mensaje venenoso va a la cola de muertos de cada suscriptor y el flujo sigue.
- **Alta disponibilidad** (`task e2e-ha`, 1 de 1): seis checkouts concurrentes, se mata una de las dos instancias de ordering a los 150 ms y los seis pedidos terminan confirmados una sola vez, con un cobro por pedido y el stock descontado exacto. La prueba no demuestra que la saga muerta estuviera a mitad de un paso; eso lo cubre el test de la saga con lease del ecosistema.
- Con testcontainers: basket y catalog contra RabbitMQ real (vaciado, duplicado, cola de muertos, cantidad invalida) y ordering publicando a dos colas.

## Hallazgo
Al llevar el outbox a RabbitMQ real aparecio un bug del ecosistema: el sink no se registraba con el `RabbitTemplate` de Spring Boot y los eventos quedaban guardados sin salir y sin error. Corregido en 2.22.1 con un test de cableado real.

## Repaso para el role play 8 y el cuestionario 8 (preparado por Claude; no reemplaza rendirlos)
1. **Por que un outbox y no publicar despues del commit?** Publicar tras el commit tiene la misma ventana: si el proceso cae entre los dos, el evento se pierde. El outbox guarda el evento en la misma transaccion que el cambio y un relay lo entrega despues, al menos una vez.
2. **Entrega al menos una vez: que consecuencia tiene?** Hay duplicados. El consumidor debe ser idempotente: Inbox con la marca (consumidor, origen, id del evento) en la misma transaccion que el efecto; el ACK va despues del commit.
3. **Pub/sub frente a competing consumers?** Pub/sub: cada suscriptor tiene su cola y recibe todos los mensajes. Competing consumers: varias instancias de un mismo servicio comparten una cola y cada mensaje lo toma una sola.
4. **Que pasa si un suscriptor cae?** Su cola durable guarda los mensajes y los aplica al volver; los demas siguen. Un mensaje que falla se reintenta y va a la cola de muertos, no frena la cola.
5. **Orden de los eventos?** Entre pedidos distintos no esta garantizado; si importa se usa una clave de particion (Kafka) o se disena el efecto para que no dependa del orden.
6. **Saga: orquestada o coreografiada?** Orquestada para el checkout (estados explicitos y compensaciones); coreografia para avisos sin compensacion como el ranking de ventas.
7. **Scale Cube?** X clonar, Y partir por funcion, Z partir los datos por clave. Aqui X e Y; Z solo cuando una base no alcance aun con indices, cache y replicas.
8. **Como escalas un servicio con estado?** Sacando el estado del proceso: sesion en el token, trabajo y saga en la base con lease y SKIP LOCKED, efectos idempotentes, balanceador con failover solo para llamadas con clave de idempotencia.
9. **Cuello de botella en la base?** Medir primero; evitar N+1 (consulta por ids), cache de lectura, read model alimentado por eventos y, mas tarde, replicas de lectura o particion.
