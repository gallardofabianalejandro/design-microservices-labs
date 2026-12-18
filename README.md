# Laboratorios: Design Microservices Architecture with Patterns & Principles

Adaptación a Spring Boot 4.2 / Java 25 (ecosistema hexagonal) del curso de Mehmet Özkaya. Una carpeta por unidad, con código, diagrama, resumen de decisiones y dos PDF (starters y cobertura; resumen de unidad).

| Unidad | Tema | Estado |
|---|---|---|
| 01-monolito | Monolito en una app | Hecha |
| 02 | + base de datos | Hecha (en 01-monolito: PostgreSQL + Flyway) |
| 03 | + UI | Hecha (en 01-monolito: SPA Angular + API v1) |
| 04 | Monolito modular | Hecha (en 01-monolito/codigo; análisis en 02-monolito-modular/ANALISIS-PREVIO.md) |
| 05 | + caché | Hecha (Redis para el catálogo) |
| Escalado | Escalado vertical y horizontal, balanceador | Hecha (en 01-monolito/codigo: nginx + k6) |
| 06 | Microservicios | En curso: etapas 1 a 4 hechas (catalog, basket y ordering como servicios con base propia, borde nginx, resiliencia y checkout repartido; el monolito queda solo con identidad; solo local); ver [03-microservicios/RESUMEN-DECISIONES.md](03-microservicios/RESUMEN-DECISIONES.md) |
| 07 | Llamadas síncronas | Hecha (etapas 1 a 4 y 8 de 03-microservicios: HTTP con resiliencia, checkout repartido e idempotente, gRPC opcional) |
| 08 | API gateway | Hecha (etapa 7: Spring Cloud Gateway con JWT, límite de tasa, circuit breaker y request id; BFF con GraphQL en la etapa 8) |
| 09 | Asíncrono con RabbitMQ | Hecha (etapa 10: publish/subscribe con exchange fanout, dos suscriptores, Inbox, cola de muertos; Scale Cube y escalado con estado; ver [ADR-U4-015](03-microservicios/docs/adr/ADR-U4-015-scale-cube-y-servicios-con-estado.md) y [ADR-U4-016](03-microservicios/docs/adr/ADR-U4-016-publish-subscribe-con-rabbitmq.md)) |
| 10 | Caché híbrida | Hecha (ADR-U4-017: L1 Caffeine + L2 Redis con invalidación por pub/sub, `task e2e-hybrid`) |
| 11 | Outbox | Hecha en lo esencial (outbox transaccional con relay en ordering y saga orquestada, ADR-U4-010 y ADR-U4-011) |

**Al terminar las unidades:** [trabajo final](TRABAJO-FINAL.md).

Las diapositivas del curso (`designv3+slides.pdf`) no se versionan.
