# ADR-U4-012 — API gateway propio (Spring Cloud Gateway WebMVC) detras de nginx

**Estado:** aceptada (2026-12-13). Reemplaza el ruteo por servicio de nginx (ADR-U4-001); nginx queda como borde estatico.

**Contexto.** nginx conocia a cada servicio (catalogo, carrito, pedidos, monolito). Con cinco servicios eso significa tocar la configuracion del borde en cada cambio, y no hay un lugar para las reglas que valen para todos: rechazar tokens invalidos antes de llegar, limitar el checkout por usuario, cortar circuitos y devolver un error uniforme cuando un servicio cae.

**Decision.**
1. **gateway-service** (Spring Cloud Gateway Server WebMVC, tren 2026.0.0 que ya importa el BOM del ecosistema con Boot 4.2): rutas por prefijo a catalog, basket, ordering e identity. nginx solo sirve la SPA y reenvia `/api` y `/.well-known` al gateway.
2. **Validacion del JWT en el borde** (RS256 por JWKS) en `/api/v1/**`; publicas `/api/auth/**`, `/.well-known/**` y la salud. El Authorization se reenvia intacto: los servicios **siguen validando** (defensa en profundidad).
3. **Limite por usuario** solo en `POST /api/v1/orders` (30 por minuto, configurable): 429 con `Retry-After`.
4. **Un circuito y un timeout por servicio**: cae un servicio, solo falla su ruta (503 `UPSTREAM_UNAVAILABLE` con `Retry-After`). El circuito cuenta fallas de conexion y timeouts, **no** las respuestas 5xx que un servicio da a proposito.
5. `X-Request-Id` (se crea si falta) y `X-Upstream` en cada respuesta; `traceparent` se conserva. Sin logica de negocio ni transformacion de cuerpos: eso es del BFF (etapa 8).
6. **Descubrimiento**: sin registro (Eureka/Consul). Los nombres los resuelve el DNS de Docker o de Kubernetes y las URLs son propiedades. Se reconsidera si hay instancias dinamicas fuera de un orquestador.
7. **Volver atras del catalogo**: `CATALOG_UPSTREAM=monolith` (con la imagen del lab 1) cambia la URL de la ruta, sin tocar codigo.

**Alternativas.** nginx con mas reglas (sin rate limit por usuario ni circuito por servicio); Spring Cloud Gateway reactivo/WebFlux (otro modelo de hilos que el resto del eShop, que usa virtual threads); un gateway gestionado (Kong, Apigee) cuando haya una plataforma que lo opere.

**Consecuencias.** Un salto mas por peticion (medido con k6) y un servicio mas que mantener y monitorear; a cambio el borde ya no cambia al agregar servicios y las politicas viven en un solo lugar. El gateway es un punto unico de falla: se despliega con varias replicas detras del balanceador.
