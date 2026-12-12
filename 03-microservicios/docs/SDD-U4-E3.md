# SDD-U4-E3 — El carrito pasa a basket-service y el checkout se reparte

Estado: implementado y probado en local (Docker Compose). Render no cambia: sigue con el monolito de la unidad 1.

## 1. Problema
Tras la etapa 2 el carrito seguía dentro del monolito y el checkout lo leía en la misma transacción que crea el pedido. Separar el carrito rompe esa transacción: ya no hay una base común donde "crear el pedido y vaciar el carrito" ocurran juntos o no ocurran. Hay que decidir el orden de los pasos, qué pasa si uno falla y cómo reintentar sin duplicar pedidos.

## 2. Alcance
- Servicio nuevo `basket-service` (base `basket`, rol `basket_svc`): carrito con versión y ETag, consulta al catálogo por HTTP (etapa 2) y `DELETE /api/v1/cart` con `If-Match`.
- Monolito (copia en `codigo/monolith`): sin módulo basket; ordering tiene sus propios tipos (`CartSnapshot`, `OrderLine`) y el puerto `CartClient` con adaptador HTTP.
- Borde: `/api/v1/cart` va a basket-service.
- Fuera de alcance: broker de eventos (unidad 11), identidad como servicio (E5), la publicación del release del ecosistema con `jwt-resource`.

**Ecosistema (cierre de la etapa):** la seguridad que catalog y basket tenían escrita a mano pasó al archetype como opción `jwt-resource` (PR #64, ADR-015 del ecosistema; 5 tests generados, caso nuevo en la matriz). Los dos servicios siguen con su copia hasta la próxima regeneración.

## 3. Diseño del checkout repartido
| Paso | Qué hace | Si falla |
|---|---|---|
| 0 | Busca un pedido con esa `Idempotency-Key` | Si existe: lo devuelve (200, `Idempotency-Replayed`); si la dirección es otra, 422 |
| 1 | Lee el carrito por HTTP (GET, con versión) | 503 `BASKET_UNAVAILABLE` + `Retry-After`; **no se toma la clave ni se crea nada** |
| 2 | En una transacción local: toma la clave, guarda el pedido, completa la clave | Todo o nada, como antes |
| 3 | Vacía el carrito (DELETE con `If-Match` = versión leída) | El pedido ya existe: se registra un aviso y se responde 201 igual |
| Reintento | Misma clave: devuelve el pedido y vuelve a intentar vaciar, **solo si el carrito tiene exactamente las líneas del pedido** | Si el carrito cambió, no se toca |

**Ventana de inconsistencia (documentada):** entre el paso 2 y el 3 el pedido existe y el carrito todavía tiene los ítems. Se cierra reintentando con la misma clave. Un broker (unidad 11) la cerraría sola; hoy no hay nada que relance automáticamente.

## 4. Contrato nuevo
- `DELETE /api/v1/cart` con `If-Match`: 204; 428 sin header; 412 si la versión no es la actual.
- Checkout: 503 `BASKET_UNAVAILABLE` es la única respuesta nueva.
- El carrito responde 503 `CATALOG_UNAVAILABLE` si el catálogo cae (igual que en E2).

## 5. Resiliencia del cliente del carrito
Timeouts 1 s / 2 s, token del usuario reenviado, reintento 2 intentos **solo en la lectura** (GET); el DELETE no se reintenta (si falla, el cliente reintenta el checkout con la misma clave). Circuit breaker compartido por nombre `basket`.

## 6. Datos
Base `basket` propia con rol propio (misma instancia de PostgreSQL). `V7` elimina el schema `basket` del monolito. Rollback: `task rollback` (imagen `u1-final`, borra los datos locales).

## 7. Pruebas
| Nivel | Qué prueba |
|---|---|
| basket-service (68) | dominio, caso de uso (incluye vaciar con versión), controller (428/412/204/422), JPA con Testcontainers, JWT real (sin token, vencido, secreto ajeno), adaptador de catálogo contra HTTP real, contrato OpenAPI |
| Monolito (92) | caso de uso del checkout con puerto simulado: éxito, carrito vacío, basket caído antes de la clave, falla al vaciar, carrito cambiado, reintento (mismo carrito / carrito distinto / basket caído), clave reutilizada, carrera; **adaptador contra servidor HTTP real**: mapeo, reintento solo en GET, circuito, timeout, token, If-Match, 412; ModularityTest y ArchUnit sin basket |
| e2e (13 + 1 omitido) | checkout idempotente por el borde; basket caído: 503 rápido, sin pedido, reintento con la misma clave al volver; con basket caído siguen login y lista de pedidos |
| Playwright lab 1 | 14/14 por el borde (compra completa, reintento sin duplicar) |
| k6 carrito | 20 VUs / 30 s: p95 del PUT 151 ms, 0 % de errores, ~215 req/s |
