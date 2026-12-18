# Repaso para entrevista — unidad 4 (microservicios, eShop)

Cada decisión con la pregunta típica de un entrevistador senior, la respuesta de 30 segundos, lo que se descartó, la evidencia en el repo y la repregunta que suele venir. Las mediciones son de una máquina local lenta: sirven por proporción, no como números de producción.

## 1. Strangler: ¿por qué empezar por un borde nginx y no por un gateway?
**Dónde está:** ADR-U4-001

**Respuesta en 30 segundos:** Para sacar una sola ruta del monolito y poder volver atrás hace falta una entrada única. nginx ya se conocía y no sumaba nada que programar. Cuando hubo cinco servicios y reglas comunes (tokens, límites, circuitos) se pasó a un gateway propio y nginx quedó como borde estático (ADR-U4-012).

**Alternativa descartada:** Gateway desde el día uno: más piezas que operar sin reglas comunes que justificarlas.

**Evidencia:** Con CATALOG_UPSTREAM=monolith el listado vuelve al monolito sin tocar código; e2e del borde.

**Repregunta trampa:** ¿Qué pasó con nginx cuando llegó el gateway? (No desapareció: sirve la SPA y delega /api).

## 2. ¿Qué significa que cada servicio tenga su base y por qué no compartir tablas?
**Dónde está:** ADR-U4-002

**Respuesta en 30 segundos:** Un servicio que comparte tablas sigue acoplado por datos: es un monolito distribuido. Cada servicio tiene su base y su rol de base, y el rol no puede entrar a otras.

**Alternativa descartada:** Una base compartida con schemas por servicio: más simple, pero un cambio de esquema rompe a otro equipo.

**Evidencia:** El rol catalog_svc no puede entrar a la base del monolito (probado). Seed duplicado temporal en E1, eliminado en E2.

**Repregunta trampa:** ¿Cómo hacés un JOIN entre servicios? (No se hace: composición por ids, ADR-U4-014).

## 3. Llamada síncrona entre servicios: ¿cómo la protegés?
**Dónde está:** ADR-U4-004

**Respuesta en 30 segundos:** Timeouts cortos, reintento solo en GET y circuit breaker. La primera dependencia de red es la más peligrosa: sin esto una lentitud del catálogo se propaga al carrito.

**Alternativa descartada:** Reintentar todo: duplica efectos en los POST.

**Evidencia:** Tests de caída y reintento en basket; e2e con el servicio caído (un breaker abierto devuelve 503 rápido).

**Repregunta trampa:** ¿Y si el POST se reintenta? (Clave de idempotencia, ADR-U4-006).

## 4. Checkout repartido sin transacción distribuida
**Dónde está:** ADR-U4-006, 010, 011

**Respuesta en 30 segundos:** Primero el pedido, después vaciar el carrito, con clave idempotente: un reintento no duplica. Después el checkout pasó a ser una saga orquestada dentro de ordering con compensaciones (stock, pago).

**Alternativa descartada:** 2PC: no existe entre HTTP y Kafka, y bloquea. Coreografía pura: más difícil de seguir y de depurar con dos pasos.

**Evidencia:** e2e de la saga 4 de 4 (camino feliz y compensación); la saga sobrevive a un reinicio porque el estado está en la base.

**Repregunta trampa:** ¿Qué pasa si falla la compensación? (Queda FAILED, se alerta y una persona decide: resume o cancel).

## 5. Outbox: ¿por qué no publicar directo al broker?
**Dónde está:** ADR-U4-010

**Respuesta en 30 segundos:** Guardar el pedido y el evento en la misma transacción garantiza que no hay evento sin pedido ni pedido sin evento. Un relay publica después, con entrega al menos una vez.

**Alternativa descartada:** Publicar tras el commit: si el proceso cae en medio, se pierde el evento.

**Evidencia:** Test de caída entre commit y publicación; consumidor idempotente con Inbox.

**Repregunta trampa:** ¿Entonces el evento puede llegar dos veces? (Sí: por eso el consumidor es idempotente).

## 6. JWT: de HS256 compartido a RS256 con JWKS
**Dónde está:** ADR-U4-009 (reemplaza a 003)

**Respuesta en 30 segundos:** Con HS256 cualquier servicio que conoce el secreto puede emitir tokens. Con RS256 solo identity firma y los demás validan con la clave pública del JWKS.

**Alternativa descartada:** Seguir con HS256 y rotar el secreto: no cambia que todos pueden firmar.

**Evidencia:** e2e de login y validación por JWKS; los servicios ya no tienen el secreto.

**Repregunta trampa:** ¿Y la rotación de claves? (JWKS con kid; el límite es la caché de la clave pública, no se probó rotación en producción).

## 7. API gateway: qué pone y qué no
**Dónde está:** ADR-U4-012

**Respuesta en 30 segundos:** Valida el token antes de llegar, limita el checkout por usuario, corta circuitos y unifica errores. No reemplaza la autorización fina de cada servicio.

**Alternativa descartada:** Dejar todo en nginx: cada servicio nuevo obliga a tocar el borde.

**Evidencia:** gateway 4 de 4 en e2e; 40 tests.

**Repregunta trampa:** ¿Es un punto único de falla? (Sí: hay que escalarlo; en el lab corre una instancia).

## 8. BFF con GraphQL y gRPC: ¿por qué las dos?
**Dónde está:** ADR-U4-013

**Respuesta en 30 segundos:** GraphQL para el cliente que arma pantallas con varios servicios y elige campos; gRPC entre servicios como opción por configuración. REST sigue por defecto.

**Alternativa descartada:** Todo REST: varias llamadas y campos de más. Todo gRPC: más acoplamiento de contrato sin ganancia medida.

**Evidencia:** k6: mediana de confirmación 1,0 s con REST y 0,72 s con gRPC (45 s, 8 usuarios), pero el tiempo lo domina el sondeo de la saga. Medición en máquina lenta: no es de producción.

**Repregunta trampa:** ¿Entonces por qué dejar gRPC? (Como opción: no cuesta código y se decide por medición).

## 9. N+1 entre servicios: ¿cómo se resuelve?
**Dónde está:** ADR-U4-014

**Respuesta en 30 segundos:** Consulta por ids en el dueño del dato (un lote, una consulta) y composición en el BFF. Si el origen cae, respuesta parcial con partial: true.

**Alternativa descartada:** Read model desde el inicio: costo de consistencia eventual y reconstrucción sin que la medición lo pida.

**Evidencia:** k6 (5 usuarios, 20 s): producto por producto 1,4 lecturas por segundo; por ids 7,0; GraphQL 8,5. Un test cuenta las sentencias SQL (una sola).

**Repregunta trampa:** ¿Cuándo sí un read model? (Cuando la llamada cruzada es la ruta crítica y el origen cae o es lento; se implementó para el ranking de ventas).

## 10. Scale Cube: ¿qué ejes usan y cuál no?
**Dónde está:** ADR-U4-015

**Respuesta en 30 segundos:** Eje X: dos instancias de ordering con el estado de la saga en la base con lease (otra instancia retoma). Eje Y: ya son microservicios. Eje Z (partir datos por clave): no se aplica todavía.

**Alternativa descartada:** Estado en memoria de la instancia: se pierde al caer.

**Evidencia:** e2e de alta disponibilidad: se mata una instancia en pleno checkout y la saga termina. No se probó réplica de lectura de PostgreSQL: en una máquina comparte disco y CPU y no mediría nada.

**Repregunta trampa:** ¿Cómo escalás escrituras? (Eje Z, sharding: no está implementado; es el tema de la unidad de datos).

## 11. Pub/sub con RabbitMQ y Kafka: ¿por qué dos brokers?
**Dónde está:** ADR-U4-016 (y 010)

**Respuesta en 30 segundos:** El broker es elegible por configuración. Para uno-a-muchos con colas propias y cola de muertos por suscriptor, RabbitMQ con exchange fanout es simple. Kafka sigue por defecto.

**Alternativa descartada:** Un tópico Kafka con varios grupos de consumo: también sirve; se eligió RabbitMQ para mostrar el modelo de colas.

**Evidencia:** e2e pub/sub 4 de 4; publicador con confirms, mandatory y returns; mensaje que falla 3 veces va a la cola de muertos.

**Repregunta trampa:** ¿Orden de eventos? (Solo dentro de una clave en Kafka; entre pedidos distintos no está garantizado).

## 12. Caché híbrida L1 + L2
**Dónde está:** ADR-U4-017

**Respuesta en 30 segundos:** Cada instancia lee de su memoria (30 s) y, si falta, de Redis; un cambio de precio avisa por Redis para que las otras olviden su copia. Si el aviso se pierde, el L1 se corrige al vencer.

**Alternativa descartada:** Solo Redis: más simple y coherente, cada lectura paga un viaje de red.

**Evidencia:** e2e 3 de 3 (el cambio se ve en la otra instancia en segundos). La comparación con k6 fue inconclusa (p95 entre 130 y 257 ms): no se puede afirmar una mejora de latencia.

**Repregunta trampa:** ¿Por qué entonces la dejaron? (Apagada por defecto; la decisión se apoya en el diseño y en el costo medido de que existe: dos capas y una ventana de desactualización).

## 13. Saga operable: ¿cómo sabés que está atascada?
**Dónde está:** Ecosistema 2.26.0

**Respuesta en 30 segundos:** Timer saga.step y gauge saga.instances por estado; indicador de salud con las atascadas; cancel() y purga; alerta de Grafana si hay sagas FAILED más de 5 minutos.

**Alternativa descartada:** Mirar logs a mano.

**Evidencia:** Tests del starter (42) y de ordering (72). La alerta carga en Grafana; no se la disparó con una saga real ni se verificó que las métricas lleguen por OTLP.

**Repregunta trampa:** ¿Quién cancela? (Una persona: pasado el punto sin retorno no hay deshacer).

## Qué NO se pudo medir (decirlo es una fortaleza)
- La alerta de saga no se disparó con una saga real ni se verificó la entrega de métricas por OTLP.
- Redis solo contra caché híbrida: ruido de la máquina, sin diferencia concluyente.
- Réplica de lectura y sharding: una sola máquina no mide nada real.
- Render sigue con el monolito del lab 1: nada de esta unidad se probó fuera del compose local.
