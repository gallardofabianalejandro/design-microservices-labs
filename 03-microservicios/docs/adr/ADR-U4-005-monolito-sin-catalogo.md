# ADR-U4-005 — El monolito deja de tener catálogo: copia en 03-microservicios y schema eliminado

**Estado:** aceptada.

**Contexto.** `01-monolito` es lo que corre en Render y no debe cambiar. Para eliminar el catálogo duplicado hay que modificar el monolito.

**Decisión.** Se trabaja sobre una **copia** en `03-microservicios/codigo/monolith` (imagen `e2-local`). Ahí se borra el módulo catalog, la migración `V6` elimina el schema `catalog` y se sacan cache y Redis (solo servían al catálogo). El rollback es volver a la imagen `u1-final` con `CATALOG_UPSTREAM=monolith` **y una base nueva** (`task rollback` hace `down -v`), porque `V6` ya borró el schema `catalog` y Flyway rechazaría el historial.

**Consecuencias.** Dos copias del monolito conviven en el repo hasta que E3 extraiga basket; la de `03` es la que evoluciona. Se acepta duplicar código a cambio de no tocar el despliegue vivo.
