# Unidad de transacciones distribuidas (clases 97 a 107)

Mapa del temario contra lo que hace este laboratorio: se señala lo implementado y se dice lo que no.

| Clase | Tema | En el laboratorio |
|---|---|---|
| 97 | Transacciones distribuidas y ACID | ACID solo dentro de cada base. Entre servicios no hay transacción distribuida: saga con consistencia final (ADR-U4-011). |
| 98 | El problema en microservicios | Cinco servicios con base propia (ADR-U4-002); el checkout toca ordering, stock y payment. |
| 99 | Bounded context y límites de la transacción | Cada transacción local queda dentro de un servicio; el pedido y el arranque de la saga van juntos. |
| 100 | SAGA: coreografía y orquestación | Orquestada en el checkout (starter saga). Coreografía solo para avisos sin compensación (OrderPlaced). |
| 101 | Transacción compensatoria | Liberar stock y reembolsar. Desde el ecosistema 2.27.0 también se compensa el paso con resultado incierto. |
| 102-103 | Dual write y Transactional Outbox | Starter outbox: evento en la misma transacción que el cambio. Con saga, SagaContext.onCommit (2.27.0). |
| 104 | Escuchar contra consultar la tabla outbox | Polling con FOR UPDATE SKIP LOCKED. No garantiza orden si un envío falla. |
| 105-107 | CDC con outbox y diseño completo | CDC no implementado (ADR-U4-010: solo con volumen real). El resto del diseño está en el lab. |

## Ref card
| Pieza | Qué resuelve | Qué todavía no | Imprescindible |
|---|---|---|---|
| Saga orquestada | Flujo con estados y compensaciones en un solo lugar | El orquestador hay que operarlo y vigilar las sagas FAILED | Sí si hay varios pasos con compensación |
| Coreografía | Desacopla avisos sin coordinador | Con muchos pasos el flujo queda disperso | No |
| Compensación | Deshace el efecto de negocio | No es un rollback: otros ya pudieron ver el dato | Sí en toda saga |
| Outbox | Evita la doble escritura | Entrega al menos una vez: el consumidor deduplica | Sí si se publica tras guardar |
| CDC | Publica leyendo el log de la base, sin polling | Suma infraestructura (Debezium, Kafka Connect) | No hasta que el polling no alcance |

## Repaso para entrevista
| Pregunta | Respuesta y evidencia |
|---|---|
| ¿Por qué no 2PC? | No existe entre servicios HTTP ni entre base y broker, y bloquea recursos. Se usa saga. Evidencia: ADR-U4-011. |
| ¿Qué es la doble escritura? | Guardar en la base y publicar al broker como dos operaciones: si una falla quedan inconsistentes. El outbox las convierte en una sola transacción local. Evidencia: starter outbox y OutboxOrderEvents. |
| Un cobro da timeout: ¿qué hacés? | No asumir que falló. Reintentar con la misma clave de idempotencia y, si se agotan los intentos, compensar también ese paso. La compensación tolera que no haya nada que deshacer. Evidencia: ecosistema 2.27.0. |
| ¿Qué es el pivote? | El primer paso que no se deshace: antes se compensa, después solo se reintenta. Acá es confirmar el pedido. Evidencia: CheckoutSagaConfig. |
| ¿Polling o CDC? | Polling por simple y portable; CDC si la latencia o la carga del polling lo justifican. Evidencia: no medimos CDC. |

## Qué no se hizo
- CDC con Debezium: sin implementar ni medir.
- Orden estricto por clave en el outbox: no se garantiza.
- Pivote remoto con resultado incierto: no está resuelto; el pivote del lab es local.
