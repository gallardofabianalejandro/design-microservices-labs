# Unidad 2 — monolito modular, cache y escalado (analisis previo)

Cubre las clases 19 a 28 del curso (diapositivas 124-195). Todavia no hay codigo: es el analisis de que cambia, que ya tenemos y que falta.
No se leyo el codigo .NET de la unidad (solo las diapositivas).

## Que pide la unidad
| Tema | Idea del curso | Equivalente en nuestro stack |
|---|---|---|
| Monolito modular | Modulos por capacidad de negocio, limites claros, un solo despliegue | Opcion `modules` del archetype: `<modulo>/{domain,application,infrastructure,api}` + Spring Modulith (ADR-007) |
| Un schema de BD por modulo | Aislamiento logico en la misma base | Flyway con `schemas` por modulo + `@Table(schema=...)` |
| Output caching con Redis | Guardar la respuesta completa de GET /products | Cache de la capa application con `@Cacheable` sobre Redis; Cache-Control en la respuesta HTTP |
| Escalar horizontalmente | Varias instancias de la API tras un balanceador | La API ya es stateless (JWT, carrito e idempotencia en BD); el balanceador lo pone Render |

## Que ya tenemos
- `modules` (Spring Modulith + jMolecules, `new_module`, `new_aggregate`, eventos con registro de publicaciones, `arch_check` en el build).
- `redis`: `CacheConfig` con `@EnableCaching` y `spring.cache.type=redis` (TTL por `CACHE_TTL`), `DistributedLock` e idempotencia en Redis; Testcontainers `redis:7-alpine`.
- API stateless: varias instancias no comparten memoria; el checkout idempotente usa la BD, no la memoria.

## Que falta (huecos del ecosistema que esta unidad va a mostrar)
1. **Schema por modulo**: el archetype no genera nada con schemas (no hay referencias a schema). Hay que agregarlo: un schema y una carpeta de migraciones por modulo, y un test que prohiba consultas cruzadas entre schemas (extiende `ModuleTablesTest`).
2. **Cache HTTP**: `CacheConfig` cachea metodos, pero no hay convencion para `Cache-Control`/ETag en GET publicos ni para invalidar al cambiar el catalogo (`@CacheEvict`).
3. **Redis en el blueprint**: `render.yaml` no sabe declarar el Key Value ni inyectar su URL.
4. **Prueba de carga y de multi-instancia**: sin esto no se puede mostrar el problema "una instancia no alcanza".

Decision de diseno: se cachea en application (casos de uso), no en el controller. Asi la regla de capas no se rompe y el mismo cache sirve a cualquier adaptador.

## Como encaja en Render
| Necesidad | Render | Impacto |
|---|---|---|
| Redis | Key Value gratis: 25 MB, 50 conexiones, solo en memoria (se pierde al reiniciar), un solo Key Value gratis por workspace | Alcanza para el cache del catalogo; el cache debe tolerar perderse |
| Varias instancias de la API | Escalar mas de una instancia es solo de planes pagos | **No se puede demostrar gratis en Render** |
| Balanceador | Lo da Render | No hay que construirlo |

Opciones para la parte de escalado: (a) demostrarlo local con docker compose (2 instancias + nginx) y dejar Render en 1 instancia con Redis; (b) pasar la API a un plan pago un rato para medir. Recomendacion: (a), y medir con (b) solo si se quiere el numero real.

## Plan propuesto (en este orden, cada paso con su test)
1. Reorganizar el lab en modulos `catalog`, `basket`, `ordering` con la opcion `modules`; comunicacion por eventos de Modulith.
2. Schema por modulo (Flyway) y test de aislamiento. Aqui se arregla el hueco 1 en el archetype.
3. Cache del catalogo con Redis + Cache-Control; invalidacion al cambiar el catalogo; test con Testcontainers.
4. `render.yaml` con Key Value; compose local con 2 instancias + nginx.
5. Diagrama, PDF de historial y README.

## Riesgos
- Migrar los datos existentes de `public` a los schemas nuevos en la base de Render sin perder los usuarios ya creados.
- Cache y checkout: el precio que se cobra no debe salir del cache.
- Key Value gratis puede reiniciarse: la API debe arrancar y responder sin Redis (degradar a leer de la BD).
