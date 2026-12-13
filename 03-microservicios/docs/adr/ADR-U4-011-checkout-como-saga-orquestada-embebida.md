# ADR-U4-011 — El checkout es una saga orquestada y embebida en ordering

**Estado:** aceptada (2026-12-13). Concreta el punto 5 de ADR-U4-010 y usa ADR-018 del ecosistema (starter de saga).

**Contexto.** El checkout ahora reserva stock en otro servicio, cobra en otro y recien despues confirma el pedido. No hay transaccion distribuida: cada paso es una llamada con su propio efecto y puede fallar a la mitad.

**Decision.**
1. **Orquestacion** (no coreografia) dentro de ordering, con el starter `saga-spring-boot-starter`: estado en PostgreSQL, un paso por vez, reintentos con espera creciente. Sin motor externo; el contrato permite cambiarlo por Temporal/Restate si un flujo largo lo pide.
2. **Pasos**: abrir pedido (su compensacion lo rechaza con el motivo) -> reservar stock (compensa: liberar) -> cobrar (compensa: reembolsar) -> **confirmar pedido (pivote)** -> confirmar stock -> capturar cobro. Antes del pivote un fallo de negocio compensa en orden inverso; despues solo se reintenta.
3. **Fallo de negocio vs transitorio**: sin stock (409) y tarjeta rechazada (402) compensan de inmediato; una caida o un 5xx se reintenta y, agotados los intentos antes del pivote, tambien compensa.
4. **Idempotencia en cada borde**: la clave que va al servicio es `sagaId:paso`; stock y payment devuelven el mismo resultado si la reciben dos veces, y liberar, reembolsar, confirmar y capturar son idempotentes.
5. **Estados del pedido**: PENDING -> CONFIRMED | REJECTED (con `rejectionReason`). `OrderPlaced` se publica por outbox **al confirmar**, no al crear: el carrito solo se vacia si el pedido salio.
6. **Servicio a servicio**: la saga corre en segundo plano, sin token de usuario. Ordering firma un JWT HS256 de servicio (`scope=internal`, 60 s) con el secreto compartido; stock y payment exigen ese scope y rechazan tokens de usuario (403).

**Alternativas.** Coreografia pura (el flujo queda repartido en tres servicios y es dificil de seguir y de probar); transaccion distribuida 2PC (no existe entre servicios HTTP); motor durable desde ya (infraestructura nueva sin un flujo que la justifique).

**Consecuencias.** El POST de checkout responde 201 con el pedido PENDING y el cliente consulta hasta CONFIRMED o REJECTED (la SPA del lab 1 no se cambia: mira el pedido en su lista). Un pedido FAILED de la saga necesita a una persona (`stuck()` / `resume()`). Pendiente: ruta de salida a RS256 para el token de servicio (hoy comparte el secreto HS256).
