# ADR-U4-002 — Base propia por servicio, kernel copiado y seed duplicado (temporal)

**Estado:** aceptada (etapa 1); la duplicación del seed se elimina en E2.

**Contexto.** Un microservicio que comparte tablas con otro sigue acoplado por datos. Hasta ahora el monolito tenía un schema por módulo, pero un solo usuario de base.

**Decisión.**
1. catalog-service tiene su propia base (`catalog`) y su propio rol (`catalog_svc`) en la misma instancia de PostgreSQL; el rol no puede conectarse a `eshop` (probado en e2e). Misma instancia por costo y simplicidad del lab; separar instancias es un cambio de configuración.
2. El *kernel* (`Text`, `Paged`, `PageResponse`, `Currencies`, `@ApiV1`, `ProblemFactory`) se **copia**, no se publica como jar: un jar común acopla los despliegues y arma un monolito distribuido. Son pocas clases; el costo de copiar es menor que el de coordinar versiones.
3. El seed de productos (ids 1–9) existe en las dos bases hasta E2, cuando basket consulte a catalog por red. Un test de paridad compara la respuesta de ambos.

**Alternativas.** Compartir la base (acopla), jar compartido (acopla), una sola fuente de datos de referencia desde ya (exige que basket llame por red, que es E2).

**Consecuencias.** Duplicación controlada y con fecha de baja. El rol no debe llamarse como el schema (hallazgo de la etapa).
