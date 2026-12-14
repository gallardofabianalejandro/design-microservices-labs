# SDD-U4-E8 — BFF con GraphQL y gRPC interno

Estado: implementada y probada en local. Requiere ecosistema 2.17.0 (starters graphql y grpc ampliados). Render no cambia. Decision en [ADR-U4-013](adr/ADR-U4-013-bff-graphql-y-grpc-por-configuracion.md).

## 1. Problema
La pantalla de carrito hace una llamada por producto y recibe campos que no muestra; el checkout y el listado de pedidos juntan datos de tres servicios en el cliente. Entre servicios no hay contrato binario ni deadline propagado.

## 2. Alcance
- **bff-service** con GraphQL de lectura: `products`, `product(id)`, `cart` (con producto resuelto por linea), `orders` y `order(id)`.
- **stock-service** suma un servidor gRPC; **ordering-service** elige REST o gRPC para stock con `app.clients.stock.transport`.
- El gateway rutea `/graphql` al BFF con el mismo token, limite y circuito.
- Fuera de alcance: mutaciones GraphQL, subscriptions, federation, gRPC hacia el navegador.

## 3. Reglas
- GraphQL exige el mismo JWT que REST (401 sin token). Profundidad maxima 8 y complejidad maxima 150; introspeccion apagada con perfil de produccion.
- Degradacion por campo: un servicio caido deja `null` en su campo y un error con `extensions.code` (`UPSTREAM_UNAVAILABLE`), el resto de la consulta responde.
- Un usuario solo ve su carrito y sus pedidos (el BFF reenvia el token; los servicios deciden).
- gRPC: mismo JWT de servicio (scope internal), deadline 2 s, `idempotency-key` = `sagaId:paso`; los errores de negocio viajan como Status + ErrorInfo y se traducen a las mismas excepciones de dominio que REST.
- Cambiar `app.clients.stock.transport` no cambia ningun resultado observable de la saga.

## 4. Pruebas
| Nivel | Que prueba |
|---|---|
| bff-service | cada consulta con upstreams de prueba, 401, degradacion por campo, limites de consulta, introspeccion apagada en production, contrato `.graphqls` |
| stock-service | adaptador gRPC in-process: reservar, liberar, confirmar, sin stock, sin token, scope faltante, idempotencia |
| ordering-service | la misma bateria de la saga con `transport=rest` y con `transport=grpc` |
| e2e compose | consulta GraphQL por el borde, BFF con catalog caido, checkout completo con gRPC activado |
| k6 | checkout rest vs grpc |

## 5. Resultados y decisiones tomadas al implementar
- **GraphQL**: `orders` es nullable (`[Order!]`) para que un ordering caido deje en null solo ese campo; el listado trae resumen (las lineas y el motivo de rechazo vienen con `order(id)`). `Product` no tiene marca porque catalog no la devuelve. El carrito resuelve el producto con una sola pasada por consulta: catalog no tiene endpoint por ids, asi que son N GET en paralelo acotado y sin repetir ids; si algun dia suma `?ids=` solo cambia el adaptador.
- **Seguridad del BFF**: el token del usuario viaja explicito de punta a punta (el fan-out corre en hilos virtuales, donde el contexto web no existe). La ruta protegida del BFF es `/graphql`.
- **gRPC**: el contrato (`stock.proto`) se copia a ordering y CI verifica que las dos copias sean identicas. Las excepciones de stock no son de dominio del ecosistema, asi que su traduccion a Status + ErrorInfo se hace con un mapeo propio del servicio.
- **Medicion (k6, 45 s, 8 usuarios, unos 105 pedidos por corrida)**: mediana de confirmacion del pedido 1,0 s con REST y 0,72 s con gRPC; p95 con cola larga en ambos por arranque en frio. El tiempo lo domina el sondeo de la saga (500 ms), no el transporte. Conclusion: **REST sigue por defecto**, gRPC queda disponible por configuracion; no se activa en payment (sin ganancia que lo justifique).
- **`IdempotentExecutor` en ordering: no se adopta.** El pedido es la fuente de verdad y evoluciona con la saga: con el ejecutor el replay devolveria una foto vieja del pedido y obligaria a duplicar la huella o a una migracion incompatible. Se mantiene `StoreIdempotencyGuard` (candado) mas la huella en el pedido.
- **Pruebas de stock gRPC**: se escribieron despues del codigo; se compenso con prueba de mutacion manual (7 mutantes: clave, limites de lineas y cantidad, replayed, liberar, confirmar y scope internal). Dos sobrevivian y se agrego el test de limites exactos; los 7 mueren.
- **Verificacion**: bff-service 66 tests, gateway 40, stock 77, ordering 69; e2e en serie contra el compose con todas las etapas (incluidos gRPC y GraphQL por el borde).
