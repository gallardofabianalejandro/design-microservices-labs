# ADR-U4-001 — Borde con nginx (y no Spring Cloud Gateway) para el strangler

**Estado:** aceptada (etapa 1).

**Contexto.** Para desviar una sola ruta al servicio nuevo y poder volver atrás hace falta una entrada única. nginx ya se usó en el lab (escalado, unidad 1), así que se conoce y no suma otra pieza que programar.

**Decisión.** nginx hace el ruteo por ruta; el destino sale de `CATALOG_UPSTREAM` (`catalog-service` o `monolith`). Cambiarlo recrea el contenedor del borde; no toca código ni imágenes.

**Alternativas.**
- *Spring Cloud Gateway:* da filtros en Java (rate limit por usuario, transformar tokens). Hoy no hay nada de eso que hacer; se evalúa en E6, cuando haya un caso real, detrás de nginx.
- *Ruteo en el front:* obliga a reconstruir y desplegar la SPA para volver atrás, y deja a otros clientes sin la entrada única.

**Consecuencias.** Un solo nginx es punto único de falla (aceptado en el lab). El borde no valida tokens: cada servicio se protege solo, así que una ruta mal configurada no abre nada. `proxy_pass` usa variable y resolver de Docker para arrancar aunque un servicio esté caído.
