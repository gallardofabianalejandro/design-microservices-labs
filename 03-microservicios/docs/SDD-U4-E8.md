# SDD-U4-E8 — BFF con GraphQL y gRPC interno

Estado: en implementacion. Requiere ecosistema 2.17.0 (starters graphql y grpc ampliados). Render no cambia. Decision en [ADR-U4-013](adr/ADR-U4-013-bff-graphql-y-grpc-por-configuracion.md).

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
