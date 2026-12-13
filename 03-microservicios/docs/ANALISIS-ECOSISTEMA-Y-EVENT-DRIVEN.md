# Análisis del ecosistema y camino a event-driven (2026-12-13)

Insumos: siete informes independientes (platform-architect, simplicity-architect, adr-engineer, spring-boot-engineer, gcp-cloud-engineer con foco en mensajería, java-testing-engineer y code-reviewer sobre E5). Esta página es la síntesis; las decisiones quedan pendientes de aprobación y se vuelven ADR.

## 1. Qué coincide en los siete informes
1. **Congelar el vaciado de carrito por HTTP** (`clearAfterOrder`, `clearIfStillTheSame`, `CartClient.clear`, DELETE con If-Match): se borra con eventos. No endurecerlo ni extraerlo.
2. **La seguridad del resource server es la duplicación que sí se extrae** (3 copias iguales, ya divergieron). Va a un modo `resource` del starter `security` con `SecurityFilterChain` reemplazable (`@ConditionalOnMissingBean`) y el decoder por propiedades nativas de Boot (`jwk-set-uri`, `issuer-uri`, `audiences`). El decoder y `JwtResourceProperties` a mano se **borran**, no se mudan.
3. **HS256 en los servicios se retira** (refresh token comparte secreto e issuer: riesgo). Queda solo para el refresh interno de identity y para local/test.
4. **Los tipos de dominio (`Text`, `Paged`, `Currencies`) no van a un starter**: un kernel de dominio compartido acopla despliegues. Se mantiene ADR-U4-002. Sí se migran lo que no es dominio y ya existe: `PageResponse` (core) y `ETags` (errors).
5. **Pruebas**: se extiende el `testing-spring-boot-starter` existente (no un módulo nuevo): reglas hexagonales y Taikai reutilizables, `TestJwts` RS256 con JWKS en memoria, helper de contrato OpenAPI, `@ServiceConnection`. Contratos entre servicios con OpenAPI (no Spring Cloud Contract). E2E en CI nocturno, no en cada PR.
6. **Eventos**: `OrderPlaced` reemplaza el DELETE; outbox transaccional en la misma transacción que el pedido; broker Kafka (KRaft) en el lab y Pub/Sub como destino GCP; CloudEvents + JSON Schema versionado (`...order.placed.v1`); dedupe del consumidor por `eventId`, no por offset.
7. **Sin AOP/anotación genérica donde esconde el flujo**: ni `@Idempotent` hoy (un solo uso; semántica de dominio), ni traducción de errores por aspecto. Sí `@Observed` en los casos de uso (application, nunca controllers/repositorios).

## 2. Hallazgos que cambian el orden
| # | Hallazgo | Fuente |
|---|---|---|
| H1 | **E5 tiene un bloqueante**: identity genera la clave RSA al arrancar si no hay PEM (cada reinicio invalida tokens; con 2 réplicas, JWKS distintos). En production debe exigir PEM; kid por thumbprint | code-reviewer |
| H2 | Faltan `aud` y `typ` en el access token; sin rotación (JWKS con clave actual + anterior) | code-reviewer |
| H3 | Autoconfig de idempotencia: el store en memoria del core le gana al JDBC del starter persistence (ordering lo instancia a mano). Rompe "estado persistido" y el inbox de eventos | simplicity |
| H4 | `IdempotentKafkaListenerSupport` deduplica por topic/partition/offset (identifica la entrega, no el evento) | simplicity |
| H5 | `kafka.outbox.enabled` está "reservado" y no hace nada (config que promete) | platform, events, simplicity |
| H6 | Docs desfasados: ADR-012 del ecosistema dice que el borrado del carrito va en la misma transacción (falso); ADR-U4-006 dice que la ventana "desaparece" (pasa a consistencia eventual) | events, spring, adr |
| H7 | ADR-U4-003 sigue ACCEPTED con HS256 aunque E5 ya es RS256; ADR-015 (jwt-resource en archetype, no starter) quedó desactualizado | adr |
| H8 | Spring Framework 7 ya trae: HTTP Service Groups (borra `BasketClientConfig/Properties`), API versioning nativo (YAGNI hasta v2), `@Retryable`/`@ConcurrencyLimit` (sin circuit breaker: Resilience4j se queda), Modulith event publication registry + externalización (outbox sin código propio) | spring |
| H9 | `catalog.json` declara `bomVersion 2.0.0-SNAPSHOT` con releases en 2.10 | platform |
| H10 | `ArchitectureTest` idéntico en 4 servicios (+ `NullMarkedPackagesTest` posiblemente redundante); `OpenApiContractTest` compara solo operaciones, no schemas; JSON del carrito escrito a mano en `BasketHttpAdapterTest` (deriva silenciosa) | testing |

## 3. Desacuerdos y cómo se resolvieron
- **Kernel compartido**: adr-engineer lo propone como starter para lo genérico; platform, simplicity y spring lo rechazan para tipos de dominio. **Se adopta la mayoría**: copia por servicio (se mantiene ADR-U4-002); si algún día se extrae, jar Java puro `platform-kernel`, nunca un starter.
- **Starter nuevo vs propiedades de Boot**: simplicity/code-reviewer prefieren borrar y usar Boot; platform/spring agregan el modo `resource` en el starter `security`. **Se adopta lo segundo con Boot por debajo** (la cadena y el converter de roles son lo único propio).
- **Outbox**: tabla propia con polling (events, como plan B) vs registro de Spring Modulith (platform, spring). **Spike de un día antes de decidir** (verificar compatibilidad con Boot 4.2 y que sirva sin estructura de módulos).
- **E6/E7**: simplicity/platform los difieren hasta que exista un disparador real; el plan del lab los incluye por objetivo didáctico del curso. **Pendiente de tu decisión** (ver §5).

## 4. Hoja de ruta propuesta (reemplaza E5→E7 lineal)
| Paso | Qué | Tipo |
|---|---|---|
| 0 | ADRs: U4-009 (cierra U4-003: RS256/JWKS, con fecha), ecosistema ADR-016 (modo `resource` en `security`, reemplazo parcial de ADR-015), U4-010 (dirección event-driven: Kafka, outbox, CloudEvents), addendum a ADR-012 y U4-006 (H6) | docs |
| 1 | E5: arreglar H1/H2 (PEM obligatorio en production, kid thumbprint, `aud`/`typ`, rotación) y mergear. El lado resource actual queda como puente | código chico |
| 2 | Ecosistema **2.11.0**: modo `resource`, fix de orden del `IdempotencyStore` (H3) con test, `DependencyUnavailableException` en errors, decidir/quitar `kafka.outbox` (H5), alinear `catalog.json` (H9) | release |
| 3 | Migrar los 4 servicios a 2.11: borrar decoders/props/SecurityConfig, `PageResponse`/`ETags` de los starters | lab |
| 4 | Ecosistema **2.12.0**: testing starter (reglas hexagonales, `TestJwts`, contrato OpenAPI con schemas, `@ServiceConnection`); failsafe para ITs; e2e nocturno en CI | release |
| 5 | Spike outbox con Modulith (1 día) → decisión → **2.13.0 eventos** + checkout con `OrderPlaced` y consumidor en basket (idempotente por versión/eventId) | release + lab |
| 6 | E6 gateway y E7 BFF/GraphQL/gRPC, con ADR previo y disparador explícito | lab |
| Condicional | `@Idempotent` (2.14.0) solo si aparece un 2º POST no repetible (pagos) | release |

## 5. Decisiones que necesito de vos
1. ¿**Kafka** para la unidad 11 (el curso podría pedir RabbitMQ; en ese caso va con ADR que lo justifique)?
2. ¿El trabajo final incluye **pagos/stock**? Si sí, habilita `@Idempotent` y la saga orquestada; si no, la saga queda solo como ADR.
3. ¿**E6/E7 antes o después de eventos**? Recomendación: después, y con ADR de "didáctico vs necesario".
4. ¿Autorizás los **releases 2.11.0 y 2.12.0** del ecosistema a medida que cada paso quede probado?
