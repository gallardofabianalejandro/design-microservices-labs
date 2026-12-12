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
| 07 | Llamadas síncronas | Pendiente |
| 08 | API gateway | Pendiente |
| 09 | Asíncrono con RabbitMQ | Pendiente |
| 10 | Caché híbrida | Pendiente |
| 11 | Outbox | Pendiente |

**Al terminar las unidades:** [trabajo final](TRABAJO-FINAL.md).

Las diapositivas del curso (`designv3+slides.pdf`) no se versionan.
