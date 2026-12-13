# ADR-U4-006 — Checkout repartido: primero el pedido, después vaciar el carrito, reintento con la misma clave

**Estado:** aceptada.

**Contexto.** Carrito y pedidos viven en bases distintas: no hay transacción común. Hay que elegir el orden y el modo de falla.

**Decisión.**
1. Leer el carrito (sin efectos), guardar el pedido y la clave de idempotencia en **una** transacción local y recién después vaciar el carrito con `If-Match`.
2. Si falla el vaciado, el pedido queda creado (el usuario ya "compró"); se registra y se responde 201. El reintento con la misma clave devuelve ese pedido y vuelve a vaciar solo si el carrito es idéntico al pedido.
3. Si el carrito no responde antes de crear el pedido: 503 sin efectos; reintentar con la misma clave es seguro.
4. Sin compensaciones, sin sagas, sin reintentos automáticos en segundo plano.

**Alternativas.** Vaciar primero y crear después (si falla el pedido se pierde el carrito del usuario: peor); transacción distribuida (2PC, no disponible ni deseable); evento `OrderPlaced` que vacía el carrito (correcto a largo plazo, requiere broker: unidad 11).

**Consecuencias.** Existe una ventana en la que el pedido está creado y el carrito aún tiene los ítems; es visible y se cierra reintentando. El día que haya broker, el paso 3 pasa a ser un consumidor de eventos y la ventana desaparece sin cambiar el contrato.

**Addendum 2026-12-13.** Con broker la ventana no "desaparece": pasa a consistencia eventual que se cierra sola (outbox + consumidor idempotente). Ver ADR-U4-010.
