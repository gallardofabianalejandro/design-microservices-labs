# Unidad 4 — microservicios (código)

Etapa 6b (pagos y stock): el checkout es una saga orquestada por ordering con **stock-service** y **payment-service** (pedido PENDING → CONFIRMED/REJECTED, compensaciones, JWT de servicio); ver docs/SDD-U4-E6B.md. Etapa 4: borde nginx + monolito (solo identidad, copia en `monolith/`) + **catalog-service** + **basket-service** + **ordering-service**. El carrito consulta al catálogo por HTTP con timeouts, reintento en GET y circuit breaker; el checkout (ordering-service) lee y vacía el carrito por HTTP (pedido primero, vaciado después, reintento con la misma Idempotency-Key). Solo local; Render sigue con el monolito del lab 1.

Etapa 7 (API gateway): **gateway-service** valida el token, limita el checkout por usuario, corta circuitos por servicio y rutea; nginx solo sirve la SPA y le reenvía `/api` y `/.well-known`. Ver `docs/SDD-U4-E7.md` y ADR-U4-012. Volver el catálogo al monolito: `CATALOG_UPSTREAM=monolith`.

Etapa 8 (BFF y gRPC): **bff-service** expone GraphQL de lectura en `/graphql` (catalogo, carrito con producto, pedidos) por el gateway; **stock-service** suma gRPC y ordering elige REST o gRPC con `STOCK_TRANSPORT` (por defecto `rest`). Ver `docs/SDD-U4-E8.md` y ADR-U4-013. Carga: `K6_SCRIPT=checkout.js task load`.

Saga observable (ecosistema 2.26.0): ordering mide su saga de checkout (timer `saga.step` por paso y resultado, gauge `saga.instances` por estado) y `observability/alerts/saga.yaml` aprovisiona en Grafana (`--profile obs`) la alerta "Sagas atascadas": avisa si `saga_instances{status="FAILED"}` sigue mayor que 0 durante 5 minutos. Para resolverlas, `orchestrator.stuck()` las lista y `resume`/`cancel` las destraban. Una señal que llega antes del paso de espera ya no se pierde.

Etapa 11 (caché híbrida, ADR-U4-017): con `task up-hybrid` catalog corre en dos instancias con L1 Caffeine local y L2 Redis compartido; `PUT /api/v1/products/{id}/price` (solo ADMIN) invalida el detalle y el listado en las dos instancias en segundos, y `task e2e-hybrid` lo prueba (3 de 3). Está apagada por defecto. La medición con k6 no mostró diferencia atribuible a la estrategia.

Etapa 10 (asincronía y escalado con estado, ADR-U4-015 y ADR-U4-016): con `task up-rabbit` ordering publica `OrderPlaced` por outbox a un exchange fanout de RabbitMQ y se suscriben **basket** (vacía el carrito) y **catalog** (ranking de ventas en `GET /api/v1/products/top-sold`), cada uno con su cola, su cola de muertos y un Inbox que evita aplicar dos veces el mismo evento. `task e2e-rabbit` prueba el flujo con RabbitMQ real: dos suscriptores, mensaje que espera con el suscriptor caído, duplicado y mensaje venenoso. Con `task up-ha` hay dos instancias de ordering detrás de un balanceador con failover y `task e2e-ha` mata una en pleno checkout. El broker se elige con `MESSAGING_BROKER=kafka|rabbit` (kafka por defecto).

Etapa 9 (lecturas que cruzan servicios, ADR-U4-014): catalog suma `GET /api/v1/products/by-ids?ids=1,2,3` (hasta 100, una sola consulta SQL); el BFF lo usa para no pedir producto por producto y expone `GET /api/v1/orders/{id}/detail` (pedido + estado actual del catalogo, `partial: true` si catalog cae), ruteado por el gateway al BFF. Comparativa de carga: `K6_SCRIPT=lecturas.js STRATEGY=rest-n|by-ids|graphql|detail task load`. El read model con eventos queda documentado, sin implementar hasta que la medicion lo pida.

Etapa 8 (gRPC interno, ecosistema 2.17.0): **stock-service** suma un servidor gRPC (`stock.v1.StockService`: `ReserveStock`, `ReleaseStock`, `CommitStock`, puerto 9090 solo en la red interna) que llama a los mismos casos de uso que REST. **ordering-service** elige el transporte hacia stock con `app.clients.stock.transport=rest|grpc` (variable `STOCK_TRANSPORT`, por defecto `rest`; destino `STOCK_GRPC_ADDRESS`, por defecto `stock-service:9090`, deadline 2 s). Mismo JWT de servicio (scope `internal`) en la metadata `authorization`, `idempotency-key` en `ReserveStock`, y `RESOURCE_EXHAUSTED` + `ErrorInfo.reason=OUT_OF_STOCK` se traduce a la misma `OutOfStockException` que el 409 de REST. `GRPC_ENABLED=false` deja stock-service solo con REST. El contrato `src/main/proto/stock/v1/stock.proto` se copia en los dos servicios (sin jar compartido) y `task proto` (y la CI) verifica que sean identicos. Activar gRPC: `STOCK_TRANSPORT=grpc docker compose up -d --no-deps ordering-service`; volver: sin la variable. Prueba: `task e2e-grpc`. Ver `docs/SDD-U4-E8.md` y ADR-U4-013.

```
cp .env.example .env
task spa && task images && task up     # http://localhost:8090
task e2e && K6_SCRIPT=carrito.js task load
task rollback                          # vuelve al lab 1 completo (borra los datos locales)
task down
```
Observabilidad (traza distribuida en Tempo): `OBSERVABILITY_ENABLED=true docker compose --profile obs up -d`, Grafana en :3000.

Los servicios usan el ecosistema 2.8.0 (`httpclient` y `resilience` corregidos). Está publicado en GitHub Packages (`GH_PACKAGES_TOKEN` con `read:packages`).

Diseño, decisiones y pruebas: [`../docs/SDD-U4-E1.md`](../docs/SDD-U4-E1.md), [`../docs/SDD-U4-E2.md`](../docs/SDD-U4-E2.md), [`../docs/SDD-U4-E3.md`](../docs/SDD-U4-E3.md), [`../docs/SDD-U4-E4.md`](../docs/SDD-U4-E4.md) y [`../RESUMEN-DECISIONES.md`](../RESUMEN-DECISIONES.md).
