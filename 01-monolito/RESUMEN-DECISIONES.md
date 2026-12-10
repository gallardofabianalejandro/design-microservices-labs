# Unidad 1 - Monolito eShop: decisiones de diseño y de código

Curso: Design Microservices Architecture with Patterns & Principles. Código en `codigo/` (Spring Boot 4.2 / Java 25), generado desde el archetype 2.5.1 del ecosistema, por capas.

## Qué hace
Catálogo de 9 productos, carrito por usuario, checkout con validación y lista de pedidos. Datos en PostgreSQL (JPA + Flyway); el carrito y los pedidos sobreviven a un reinicio. Cada persona crea su cuenta (JWT) y ve solo lo suyo.

## Evolución: de monolito con páginas a 3 capas (etapa 2)
| Etapa | Qué era | Problema que apareció |
|---|---|---|
| 1 | Monolito con páginas del servidor (Thymeleaf + htmx), datos en memoria, un usuario fijo | Los datos se perdían al reiniciar |
| 1b | Misma app, datos en PostgreSQL | La presentación seguía pegada al backend: no se podía desplegar, escalar ni reutilizar por separado, ni servir a otro cliente (móvil, banco) |
| 2 | **SPA Angular (Static Site) + API REST stateless `/api/v1` + PostgreSQL** | Resuelto: tres capas independientes con un contrato (OpenAPI) entre front y API |

Por qué cada decisión de la etapa 2:
- **Front separado (SPA estática)**: se despliega y escala solo, cuesta casi nada y se puede reemplazar sin tocar la API. Angular sobre React por convención del ecosistema (el archetype ya lo trae: formularios, router e inyección de dependencias incluidos).
- **Contrato primero (`openapi/openapi.yaml`)**: el front y la API se ponen de acuerdo en un documento, y un test falla si el código expone operaciones distintas.
- **Rewrite de `/api/*` en el Static Site (mismo origen)**: la cookie de refresh es `SameSite=Strict` y `onrender.com` está en la Public Suffix List, así que un front y una API en subdominios distintos no la comparten. Con el rewrite el navegador ve un solo origen y no hace falta CORS. Latencia extra del proxy sin medir; alternativa documentada: CORS + cookie con `SameSite=None`.
- **JWT en memoria + refresh en cookie HttpOnly**: un XSS no puede leer el token; el reload no pierde la sesión.
- **El usuario sale siempre del token** (nunca de la URL ni del cuerpo): un pedido ajeno devuelve 404, no 403, para no revelar que existe.
- **ETag/If-Match obligatorio en el carrito (`@Version`)**: dos pestañas o dispositivos ya no se pisan en silencio: 428 sin el header, 412 si está viejo, 409 si chocan en el mismo instante. El front recarga el estado vigente y avisa.
- **`PUT /cart/items/{id}` con cantidad absoluta**: repetirlo da el mismo resultado (idempotente por diseño); "agregar" es "dejar en N+1".
- **Idempotency-Key en el checkout**: la clave, el pedido y el borrado del carrito van en una sola transacción; reintentar tras perder la respuesta devuelve el mismo pedido (200) en vez de crear otro. La misma clave con otra dirección se rechaza (422). Se guarda una huella SHA-256 de la dirección.
- **Errores RFC 9457 con `errorCode` estable**: el front decide qué mostrar por código, no por texto.
- **Montos como string decimal** y **paginación con tope (100)**: sin pérdida de precisión ni respuestas sin límite.
- **El pedido guarda las líneas** con nombre y precio del momento de la compra.

## Etapa 3: monolito modular, cache y escalado
- **Módulos** catalog, basket, ordering, identity y shared; se hablan solo por `domain.model` y `domain.port.in`.
- **Un schema por módulo** (migración V5). `idempotency_keys` queda en `public` hasta publicar el starter con tabla configurable.
- **Cache en la capa application**; si Redis cae se lee de la base y la salud sigue `UP`.
- **Escalado** probado en local con `compose.scale.yml` (2 instancias tras nginx). En Render exige plan pago.
- **En Render**: etapa 3 desplegada (cache en un Key Value gratis). Timeouts de Redis en 5 s: la primera conexión del plan free tardó ~3,6 s.

## Equivalencias con el curso (.NET)
| .NET | Acá |
|---|---|
| Blazor Server | Angular (SPA) + API REST |
| EF Core InMemory + DbContext | puertos de salida + adaptadores JPA (PostgreSQL) |
| DataSeeder | migración Flyway `V2__seed_products.sql` |
| DataAnnotations | Bean Validation (`CheckoutRequest`) + validación en el dominio |
| Aspire / ServiceDefaults | sin orquestador todavía; starters core, errors, observability |

## Decisiones de diseño que se mantienen
- Records inmutables que se validan solos en `domain/model`.
- La lógica del carrito vive en `ShoppingCart`, no en el acceso a datos ni en los controllers.
- Un caso de uso por intención, con puertos de entrada y salida; los controllers solo traducen HTTP.
- Precio y nombre se copian al carrito al agregar (como el curso).
- Cobertura por paquete como barrera: no se bajó el umbral.
- La API responde DTOs de `api/response`, nunca objetos de `domain.model`.

## Límites conocidos
- El registro abierto (`APP_AUTH_REGISTRATION_ENABLED=true`) es solo para el lab; en un cliente real va apagado.
- El Static Site gratuito de Render con la API gratuita dormida: la primera visita tarda ~1 minuto (el front lo avisa).
- La base gratuita de Render vence a los 30 días y la cuenta admite una sola.
- El cliente TypeScript está escrito a mano contra el contrato; la generación automática desde `openapi.yaml` queda como mejora (SDD-012).
- Sin cobro, envío ni cancelación: el estado del pedido solo conoce `PLACED`.

## Hallazgos para el ecosistema
- La autoconfiguración de `persistence` pierde contra el `IdempotencyStore` en memoria del core aunque se active `app.infra.persistence.idempotency.enabled`: la clave no sobrevive a un reinicio. El lab instancia `JdbcIdempotencyStore` a mano; hay que arreglarlo en el starter.
- `jwt-auth` es código generado, no un starter: cada servicio copia ~25 clases.
- Faltan helpers de ETag/If-Match y de Idempotency-Key en el starter de errores/core.
- El archetype no genera front separado ni `render.yaml` de Static Site (SDD-012).

## Documentos
- `diagrama/arquitectura-general-{1-monolito,2-tres-capas,3-modulith}.png`: vista general con íconos de cada etapa. Cada cambio de arquitectura suma una nueva, sin modificar las anteriores.
- `diagrama/componentes.drawio` (vista general y una página por etapa, con PNG): componentes y relaciones; se regenera con `diagrama/componentes.py`.
- `historial-arquitectura.pdf`: etapas, decisiones con pros y contras, desafios y soluciones (se regenera en cada etapa).
- `diagrama/evolucion-3-capas.drawio|png` y `diagrama/infografia-evolucion.png` (fuente: `evolucion-3-capas.html`).
- `starters-y-cobertura.pdf`: starters usados y qué le falta al ecosistema.

## Verificado y no verificado
Verificado (2026-12-09): 124 tests de la API (PostgreSQL y Redis reales), 14 e2e de Playwright y compose con 2 instancias. Las etapas 2 y 3 se probaron a mano en Render. No verificado: persistencia de los datos previos a V5 en Render, latencia del rewrite y arranque en frío, Grafana.

## Etapa 4: escalado horizontal (clases 29-34)

**Problema:** una sola instancia tiene un techo de peticiones. **Decisión:** varias instancias iguales detrás de un balanceador (nginx), sin cambiar código, porque la API no guarda sesión en memoria.

Medido en local (k6, 40 usuarios virtuales, 60 s de medición tras 60 s de calentamiento, una corrida por caso, 0 errores):

| Caso | Peticiones/s | p95 |
|---|---|---|
| 1 instancia, 0,5 CPU | 49 | 1,31 s |
| 1 instancia, 1 CPU | 166 | 0,42 s |
| 2 instancias, 0,5 CPU | 54 | 1,88 s |
| 2 instancias, 1 CPU | 335 | 0,32 s |
| 1 instancia, 0,5 CPU, 3 min de calentamiento | 83 | 0,88 s |
| 2 instancias, 0,5 CPU, 3 min de calentamiento | 144 | 0,76 s |

- **Vertical (clase 30):** duplicar la CPU de una instancia rinde más que duplicarlo con instancias chicas: con 0,5 CPU la JVM pasa la prueba compilando y recolectando memoria. Tiene techo y deja un solo punto de falla.
- **Horizontal:** con 1 CPU por instancia, la segunda duplica el rendimiento.
- **Algoritmos (clase 31):** round robin y least_conn repartieron 50/50; el ponderado 3 a 1; `ip_hash` mandó todo a una instancia (todas las peticiones salían de la misma IP); el hash consistente por token fija cada usuario a una instancia.
- **Sesión pegajosa:** no hace falta, porque no hay sesión en el servidor.
- **Failover:** al detener `api-2` con carga falló 1 de 23.572 peticiones, un `POST` de pedido (nginx no reintenta peticiones no idempotentes). El cliente lo repite con la misma `Idempotency-Key`.
- **Límites de la prueba:** todo corre en una misma máquina (el generador de carga compite por CPU) y PostgreSQL es uno solo: no mide el escalado de la base.
