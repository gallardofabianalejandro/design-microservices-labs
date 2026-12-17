# ADR-U4-013 — BFF con GraphQL y gRPC interno, elegibles por configuracion

**Estado:** aceptada (2026-12-13). Se apoya en ADR-019 del ecosistema (REST, GraphQL y gRPC como adaptadores del mismo caso de uso) y en ADR-U4-012 (gateway).

**Contexto.** Con el gateway (E7) la API sigue siendo REST puro: una pantalla de carrito necesita pedir el carrito y, por cada linea, el producto; el checkout junta carrito, direccion y pedido. El cliente hace varias llamadas y recibe campos que no usa. Entre servicios, ordering llama a stock y payment por REST con JSON, sin contrato binario ni deadline propagado.

**Decision.**
1. **bff-service** (nuevo, detras del gateway): expone **GraphQL de solo lectura** en `/graphql` con las consultas que la SPA usa juntas (catalogo con detalle, carrito con productos resueltos, mis pedidos). Llama a catalog, basket y ordering por REST con el token del usuario reenviado. Las escrituras (carrito, checkout) siguen en REST: GraphQL no las toca en esta etapa.
2. **Agregacion en el BFF, no en el gateway.** El gateway sigue sin logica de negocio (ADR-U4-012). El BFF pide en paralelo lo independiente y degrada por campo: si catalog cae, el carrito responde con las lineas y `product: null` mas un error parcial, no con todo caido.
3. **gRPC interno ordering -> stock**, con el mismo caso de uso detras: stock-service agrega un adaptador gRPC (`ReserveStock`, `ReleaseStock`, `CommitStock`) junto al REST. ordering elige el cliente con `app.clients.stock.transport=rest|grpc` (por defecto `rest`). Mismo JWT de servicio en metadata, mismo contrato de errores (out-of-stock -> RESOURCE_EXHAUSTED con `ErrorInfo.reason=OUT_OF_STOCK`, que ordering traduce a la misma excepcion de dominio que con REST), deadline por defecto de 2 s, `idempotency-key` en metadata. payment sigue en REST: es la comparacion de control.
4. **Medicion**: k6 del checkout con `transport=rest` y con `grpc`, mismo escenario, para decidir con numeros si gRPC se queda activado.
5. Todo viene de los starters del ecosistema (2.17.0: `graphql`, `grpc` ampliado y capacidades del archetype), no de codigo propio del lab.

**Alternativas.** GraphQL tambien para escrituras (descartada: idempotencia y errores de negocio ya estan resueltos en REST y mezclarlo duplica contratos); agregar en el gateway (descartada); gRPC en todos los servicios (descartada: sin cliente que lo justifique, solo el par con mas trafico y contrato estable); Federation (fuera de alcance con un solo grafo).

**Consecuencias.** Un servicio mas y dos contratos nuevos (`.graphqls`, `.proto`) que versionar con tests de contrato. Si el BFF cae, la SPA conserva REST por el gateway (se mantiene todo lo existente). El adaptador gRPC agrega un puerto interno por servicio.

**Regla de decision para gRPC (2026-12-17).** REST sigue siendo la regla entre servicios; gRPC se habilita **por par de servicios** solo si se cumplen las dos condiciones: (a) la medicion con k6 muestra que esa llamada esta en la ruta critica (por ejemplo mas del 20 % del tiempo total de la operacion) y (b) el contrato es estable (pocos cambios por release, `.proto` versionado con test de contrato). Con una sola condicion no alcanza: una llamada rapida o un contrato que cambia seguido cuestan mas en herramientas que lo que ahorran en latencia. Hoy solo ordering -> stock cumple (a); payment queda en REST como control.

**Resultado de la medicion (2026-12-14).** k6 sobre el checkout completo, 45 s y 8 usuarios: mediana de confirmacion 1,0 s con REST y 0,72 s con gRPC. La diferencia es chica frente al sondeo de la saga, asi que se mantiene `rest` por defecto; gRPC queda como opcion por configuracion y no se extiende a payment.
