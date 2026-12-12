# ADR-U4-004 — Basket consulta al catálogo por HTTP síncrono, con timeouts, reintento en GET y circuit breaker

**Estado:** aceptada.

**Contexto.** Al separar catalog, el carrito necesita nombre y precio del producto en cada alta. Es la primera dependencia de red entre servicios.

**Decisión.**
1. HTTP síncrono (`@HttpExchange`), porque el alta del carrito necesita la respuesta ya y el precio debe ser el vigente.
2. Timeouts 1 s / 2 s; reintento 2 intentos solo en GET; circuit breaker que ignora 404.
3. Falla del catálogo = 503 `CATALOG_UNAVAILABLE` + `Retry-After`, sin degradar con datos viejos (un precio inventado es peor que un error claro).
4. El puerto vive en el dominio de basket con un tipo propio (`CatalogProduct`): el contrato entre servicios es el JSON, no una clase compartida.

**Alternativas.** Copiar los precios al carrito por eventos (consistencia eventual, requiere broker: unidad 11); caché local del catálogo en basket (sirve datos viejos si el catálogo cae); gRPC (etapa 7).

**Consecuencias.** El alta depende de la disponibilidad del catálogo; el resto del carrito no. Los umbrales se ajustan con mediciones reales por servicio.
