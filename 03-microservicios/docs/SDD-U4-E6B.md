# SDD-U4-E6B — Pagos y stock: el checkout como saga

Estado: implementada y probada en local. Requiere ecosistema 2.16.0 (saga-spring-boot-starter; idempotencia con resultado guardado). Render no cambia. Decision en [ADR-U4-011](adr/ADR-U4-011-checkout-como-saga-orquestada-embebida.md).

## 1. Problema
El pedido se confirmaba sin cobrar ni reservar stock. Con pagos y stock en otros servicios hay que decidir que pasa si el cobro falla despues de reservar, o si el stock se cae a mitad del checkout.

## 2. Alcance
- **stock-service** (nuevo): reservas por pedido, todo o nada, a prueba de carrera; liberar y confirmar idempotentes. BD propia.
- **payment-service** (nuevo): cobro contra un proveedor simulado (`tok_visa` aprueba, `tok_declined` rechaza); reembolso y captura idempotentes. BD propia.
- **ordering-service**: el pedido nace PENDING y una saga lo lleva a CONFIRMED o REJECTED; JWT de servicio para llamar a stock y payment.
- Fuera de alcance: proveedor de pagos real, envios, reabastecimiento, motor de saga externo.

## 3. Contratos (todos /api/v1, scope internal)
| Servicio | Operacion | Resultado |
|---|---|---|
| stock | POST /reservations (Idempotency-Key) | 201; misma clave o pedido: 200 sin descontar de nuevo; sin stock: 409 OUT_OF_STOCK |
| stock | POST /reservations/{orderId}/release \| commit | 204, idempotente |
| payment | POST /payments (Idempotency-Key) | 201 AUTHORIZED; rechazo: 402 PAYMENT_DECLINED (queda registrado y no vuelve al proveedor) |
| payment | POST /payments/{orderId}/refund \| capture | 204, idempotente |
| ordering | POST /orders | 201 con status PENDING (+ paymentToken opcional); GET /orders/{id} muestra CONFIRMED o REJECTED con motivo |

## 4. Saga
Abrir pedido -> reservar stock -> cobrar -> **confirmar pedido (pivote)** -> confirmar stock -> capturar cobro. Antes del pivote se compensa en orden inverso (reembolsar, liberar, rechazar con motivo); despues solo se reintenta. Detalle de reglas en el ADR.

## 5. Pruebas
| Nivel | Que prueba |
|---|---|
| starter saga (18 + 1) | camino feliz, compensacion en orden inverso, transitorio con espera, agotados antes y despues del pivote, compensacion que falla, espera de senal con plazo, inicio idempotente, dos orquestadores en carrera, lease vencido con resultado tardio descartado, pool con auto-commit apagado |
| stock-service (57) | reservas todo o nada, 100 hilos contra stock 50 (exactamente 50 reservas), misma clave 20 veces = un descuento, 401/403 |
| payment-service (51) | un solo cobro con 24 hilos y la misma clave, rechazo persistido, estados de reembolso/captura, token nunca logueado |
| ordering (57) | caso de uso, adaptadores HTTP (409/402/5xx), JWT de servicio, saga contra PostgreSQL real con stock y cobro simulados: confirma, sin stock, tarjeta rechazada, stock caido y reintento |
| e2e compose (en serie) | pedido feliz (stock baja, carrito se vacia), tarjeta rechazada (stock vuelve, carrito se conserva), sin stock (no se cobra), stock-service caido (queda PENDING y termina al volver) |

## Resultado (2026-12-13)
- 20 e2e en serie pasan (incluidos los de etapas anteriores); Playwright 14/14 (el test de compra espera el vaciado del carrito recargando, porque ahora es eventual); confirmacion tipica del pedido en ~350 ms.
- Bug real hallado por la integracion: el orquestador del starter dejaba sin confirmar sus escrituras con un pool en auto-commit apagado (el de los servicios); corregido con test que lo reproduce.
