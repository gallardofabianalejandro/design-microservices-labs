# Unidad 4 — microservicios (código)

Etapa 2: borde nginx + monolito sin catálogo (copia en `monolith/`) + **catalog-service**. El carrito consulta al catálogo por HTTP con timeouts, reintento en GET y circuit breaker. Solo local; Render sigue con el monolito del lab 1.

```
cp .env.example .env
task spa && task images && task up     # http://localhost:8090
task e2e && K6_SCRIPT=carrito.js task load
task rollback                          # vuelve al lab 1 completo (borra los datos locales)
task down
```
Observabilidad (traza distribuida en Tempo): `OBSERVABILITY_ENABLED=true docker compose --profile obs up -d`, Grafana en :3000.

Los servicios usan el ecosistema 2.8.0 (`httpclient` y `resilience` corregidos). Mientras no esté publicado, instalarlo en el `.m2` local.

Diseño, decisiones y pruebas: [`../docs/SDD-U4-E1.md`](../docs/SDD-U4-E1.md), [`../docs/SDD-U4-E2.md`](../docs/SDD-U4-E2.md) y [`../RESUMEN-DECISIONES.md`](../RESUMEN-DECISIONES.md).
