# ADR-U4-008 — ordering-service se genera con el archetype; el monolito queda solo con identity

**Estado:** aceptada.

**Contexto.** Cuarto corte del strangler. Ordering ya dependía de basket solo por HTTP y del usuario solo por el token.

**Decisión.**
1. ordering-service nace del archetype 2.9.0 con `jwt-resource` (valida sin emitir) y se le agrega el código de ordering movido tal cual: sin reescribir el dominio.
2. El monolito conserva únicamente identity (usuarios, login, refresh); sus migraciones V6–V8 borran lo que se mudó. En E5 pasa a ser identity-service.
3. `idempotency_keys` es de quien la usa: ordering-service la crea en su base.

**Alternativas.** Copiar el servicio de basket a mano (la opción que se evitó con `jwt-resource`); dejar pedidos en el monolito hasta E5 (retrasa el cierre del strangler).

**Consecuencias.** Un servicio nuevo se arma en minutos y pasa ArchUnit/Taikai/NullAway desde el primer `verify`. El código repetido (fábrica de errores) ya fue al ecosistema.
