# ADR-U4-014 — Lecturas que cruzan servicios: composicion, BFF y read model

**Estado:** aceptada (2026-12-17). Complementa ADR-U4-013 (BFF con GraphQL) y usa los read models del ecosistema 2.21.0 y el Inbox de 2.19.0.

**Contexto.** Una pantalla como "detalle de mi pedido" junta datos de dos servicios: lo comprado (ordering, con precio y nombre al momento de comprar) y lo que el catalogo dice hoy (imagen, precio actual, si el producto sigue existiendo). Pedirlo producto por producto es un N+1 por la red: con 20 lineas son 21 llamadas y la latencia crece con el tamano del pedido. Hay cuatro formas de resolverlo y conviene saber cuando usar cada una.

**Decision.**
1. **Consulta por ids en el servicio dueno del dato.** catalog expone `GET /api/v1/products/by-ids?ids=1,2,3` (hasta 100, una sola consulta SQL, los inexistentes se omiten). Cualquier consumidor evita el N+1; un test cuenta las sentencias SQL (una sola) y el BFF parte lotes de mas de 100.
2. **Composicion de API en el BFF para el detalle.** `GET /api/v1/orders/{id}/detail` (REST, por el gateway) pide el pedido y una sola vez los productos; si catalog cae, devuelve el pedido con `partial: true` y `catalog.status = UNAVAILABLE` por linea. Lo comprado es la fuente de verdad; el catalogo solo lo enriquece. El mismo caso de uso sirve a GraphQL.
3. **GraphQL se mantiene para clientes que eligen campos** (la SPA del carrito, con `@BatchMapping` para no repetir llamadas). No se reemplaza ni se agrega otro protocolo: REST compuesto y GraphQL comparten los casos de uso y los clientes de los servicios.
4. **Read model cuando la lectura es muy frecuente o los servicios cruzados son lentos o inestables.** Una vista `order_detail_view` en Mongo alimentada por eventos (`OrderPlaced`, cambios de precio) con `ReadModelRepository.upsertIfNewer` (ecosistema 2.21.0) e Inbox para no perder ni duplicar. Cuesta consistencia eventual y un proceso de reconstruccion; **no se implementa hasta que la medicion lo pida** (el detalle compuesto con una llamada a catalog es suficiente hoy).
5. **JSON:API: no se adopta.** No aporta nada a los clientes actuales (GraphQL ya resuelve la seleccion de campos y las relaciones) y agregaria un tercer contrato a mantener.

**Cuando usar cada una.**
| Situacion | Opcion |
|---|---|
| Dos servicios, datos chicos, una llamada extra tolerable | Consulta por ids + composicion en el BFF |
| Cliente que elige campos o junta muchas relaciones | GraphQL |
| La llamada cruzada es la ruta critica y el origen cae o es lento | Read model con eventos |
| Datos de usuario cacheados | Clave con usuario/tenant (`scopedKeyGenerator`), TTL por cache |

**Medicion.** `load/lecturas.js` corre el mismo escenario con `STRATEGY=rest-n` (producto por producto), `by-ids` (una llamada), `graphql` y `detail` (si se da `ORDER_ID`). Se compara p95, llamadas internas y errores con un servicio caido. La decision de pasar a read model se toma con esos numeros, no antes.

**Resultado de la medicion (2026-12-17).** k6 por el borde, 5 usuarios, 20 s, leyendo los 9 productos del catalogo, en una maquina local lenta (los numeros absolutos no sirven, la proporcion si):

| Estrategia | Peticiones por lectura | Lecturas completas por segundo | Mediana por peticion | Errores |
|---|---|---|---|---|
| `rest-n` (producto por producto) | 9 | 1,4 | 253 ms | 0 % |
| `by-ids` (una llamada) | 1 | 7,0 | 410 ms | 0 % |
| `graphql` (`products(size: 9)`) | 1 | 8,5 | 243 ms | 0 % |

Cada peticion por ids tarda mas que un GET suelto, pero la lectura completa rinde unas 5 veces mas que producto por producto con los mismos usuarios, porque el costo dominante es el numero de viajes. El detalle compuesto (`detail`) se probo de punta a punta con un pedido real (e2e) pero no se midio con k6; el read model se implemento despues (ranking de ventas, abajo) pero no se comparo con k6 porque no hay una alternativa en vivo equivalente contra la cual medirlo. Con 20 s y una maquina cargada el p95 varia mucho: repetir en un entorno estable antes de fijar umbrales.

**Read model implementado (2026-12-18): ranking de ventas.** catalog guarda `catalog.product_sales` (unidades por producto) y lo alimenta suscribiendose a `OrderPlaced` (ADR-U4-016) con Inbox, de modo que un evento repetido no suma dos veces. `GET /api/v1/products/top-sold?limit=` (1 a 20, 5 por defecto) lo lee con una consulta indexada mas una por ids a los productos, sin llamar a ordering. Es eventualmente consistente y solo se alimenta con el broker RabbitMQ; en modo kafka responde vacio. **Medicion (k6, 5 usuarios, 30 s, maquina local sin otra carga, 0 % de errores).** `top-sold`: p95 de 21 a 44 ms (la primera corrida incluye el calentamiento); `by-ids`: p95 de 20 a 26 ms. Leer el ranking cuesta lo mismo que leer una pagina de productos por ids, y no depende de cuantos pedidos haya (una consulta sobre `product_sales`, sin llamar a ordering). Con la maquina saturada por otras tareas los dos se degradaron igual (p95 de 3 s y circuit breakers abiertos), por eso esas corridas se descartaron. Es una prueba de latencia local, no de capacidad.

**Replica de lectura de PostgreSQL: no se implementa.** En una sola maquina la replica comparte disco y CPU con el primario y no mediria nada real; se evalua en un entorno con recursos separados, cuando la lectura sea el cuello (ver ADR-U4-015).

**Consecuencias.** Un endpoint nuevo en catalog (contrato OpenAPI versionado con test) y otro en el BFF; ruta propia en el gateway (`/api/v1/orders/*/detail` va al BFF y no a ordering). El BFF protege `/graphql` y `/api/**`; el resto sigue denegado.
