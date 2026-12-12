# Unidad 4 — microservicios (código)

Etapa 1: borde nginx + monolito (imagen fija local) + **catalog-service**. Solo local; Render sigue con el monolito.

```
cp .env.example .env
task spa && task images && task up     # http://localhost:8090
task e2e && task load
task rollback                           # el catalogo vuelve al monolito
task down
```
Diseño, decisiones y pruebas: [`../docs/SDD-U4-E1.md`](../docs/SDD-U4-E1.md) y [`../RESUMEN-DECISIONES.md`](../RESUMEN-DECISIONES.md).
