# Trabajo final: mini plataforma de pagos (desde cero)

Anotado el 10/12/2026. Para revisar y hacer al terminar los laboratorios (unidades 06 a 11).

**Objetivo:** un ejemplo propio que cubra un perfil de desarrollador fullstack en medios de pago, con camino a Platform Architect.

## Alcance
- API de pagos con clave de idempotencia.
- Cola con reintentos y cola de errores.
- Webhook al comercio y conciliación diaria.
- Pantalla simple para ver pagos y estados.
- Especificaciones en OpenSpec (https://github.com/Fission-AI/OpenSpec) y decisiones en ADR.
- CI/CD, contenedores y métricas.
- Registro de revisión de agentes: qué propuso, qué se rechazó y por qué.

## Estudio previo
- OpenSpec: proponer, implementar, archivar.
- Frontend (angular.dev): formularios, HTTP, errores, autenticación.
- Medios de pago: autorización, captura, compensación, liquidación, contracargo; PCI DSS y tokenización.

## Reglas
- Proyecto nuevo sobre el ecosistema, con datos inventados: sin código ni cifras de ningún cliente o empleador.
- AWS es opcional (GCP alcanza).
