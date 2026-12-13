# Unidad 4 — microservicios (código)

Etapa 6b (pagos y stock): el checkout es una saga orquestada por ordering con **stock-service** y **payment-service** (pedido PENDING → CONFIRMED/REJECTED, compensaciones, JWT de servicio); ver docs/SDD-U4-E6B.md. Etapa 4: borde nginx + monolito (solo identidad, copia en `monolith/`) + **catalog-service** + **basket-service** + **ordering-service**. El carrito consulta al catálogo por HTTP con timeouts, reintento en GET y circuit breaker; el checkout (ordering-service) lee y vacía el carrito por HTTP (pedido primero, vaciado después, reintento con la misma Idempotency-Key). Solo local; Render sigue con el monolito del lab 1.

Etapa 7 (API gateway): **gateway-service** valida el token, limita el checkout por usuario, corta circuitos por servicio y rutea; nginx solo sirve la SPA y le reenvía `/api` y `/.well-known`. Ver `docs/SDD-U4-E7.md` y ADR-U4-012. Volver el catálogo al monolito: `CATALOG_UPSTREAM=monolith`.

```
cp .env.example .env
task spa && task images && task up     # http://localhost:8090
task e2e && K6_SCRIPT=carrito.js task load
task rollback                          # vuelve al lab 1 completo (borra los datos locales)
task down
```
Observabilidad (traza distribuida en Tempo): `OBSERVABILITY_ENABLED=true docker compose --profile obs up -d`, Grafana en :3000.

Los servicios usan el ecosistema 2.8.0 (`httpclient` y `resilience` corregidos). Está publicado en GitHub Packages (`GH_PACKAGES_TOKEN` con `read:packages`).

Diseño, decisiones y pruebas: [`../docs/SDD-U4-E1.md`](../docs/SDD-U4-E1.md), [`../docs/SDD-U4-E2.md`](../docs/SDD-U4-E2.md), [`../docs/SDD-U4-E3.md`](../docs/SDD-U4-E3.md), [`../docs/SDD-U4-E4.md`](../docs/SDD-U4-E4.md) y [`../RESUMEN-DECISIONES.md`](../RESUMEN-DECISIONES.md).
