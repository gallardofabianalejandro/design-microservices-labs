# SDD-U4-E1 — catalog-service y borde nginx (primer paso a microservicios)

Estado: implementado y probado en local (Docker Compose). Render no cambia: sigue con el monolito de la unidad 1.

## 1. Problema
El monolito modular escalado sigue siendo un solo despliegue: todos los módulos se publican y escalan juntos. El curso propone partirlo con el patrón **Strangler Fig**: sacar una capacidad por vez, detrás de una entrada única, y poder volver atrás.

## 2. Alcance de la etapa 1
- Un servicio nuevo, **catalog-service**, con **base de datos propia**.
- Un **borde nginx** que desvía solo `GET /api/v1/products` al servicio nuevo; el resto (y la SPA) sigue como antes.
- Volver atrás con una variable (`CATALOG_UPSTREAM=monolith`), sin tocar código.
- Fuera de alcance (etapas siguientes): que basket llame a catalog por red (E2), separar basket y ordering (E3-E4), identity y RS256 (E5), gateway y discovery (E6), BFF/GraphQL/gRPC (E7).

**Por qué catalog primero:** solo lectura, no depende de nadie, es el de más tráfico y nadie lo llama por red todavía. Con catalog caído, el login, el carrito y los pedidos siguen funcionando; falla solo la pantalla del catálogo.

## 3. Estructura del repo
```
03-microservicios/
  codigo/
    pom.xml              agregador sin herencia (solo <modules>)
    Taskfile.yml         up | e2e | load | rollback | spa | down
    compose.yml          proyecto eshop-micro: postgres, monolith, catalog-service, edge (+ lgtm, k6 por profile)
    catalog-service/     proyecto independiente generado con el archetype 2.7.2 (su propio .mvn, parent y version)
    edge/                nginx: ruteo por ruta + proxy comun
    db/init/             una instancia PostgreSQL, dos bases y dos roles
    e2e/                 pruebas de la etapa (node:test, sin dependencias)
    load/catalogo.js     k6 contra el borde
  diagrama/              diagramas de la unidad
  docs/                  este SDD y los ADR
```
Cada servicio es un proyecto Maven independiente: sin parent común ni jar compartido (un jar compartido sería un monolito distribuido). El monolito entra al compose como imagen **fija local** `gallardofabian/eshop-monolith:u1-final` (nunca `latest`, nunca push).

## 4. Diseño
| Pieza | Decisión |
|---|---|
| Ruteo | `location = /api/v1/products` → `${CATALOG_UPSTREAM}`; `/api/` → monolito; `/` → SPA (como el Static Site de Render). Header `X-Upstream` indica quién respondió. |
| Resolución de nombres | `proxy_pass` con variable y `resolver` de Docker: nginx arranca aunque catalog-service esté caído y responde 502/503 solo en esa ruta. |
| Trazabilidad | `traceparent` pasa sin tocar; `X-Request-Id` se conserva o se genera y los servicios lo devuelven. |
| Datos | Base `catalog`, rol `catalog_svc` (sin permiso sobre `eshop`), schema `catalog`, Flyway V1 (tabla) y V2 (seed ids 1–9 idéntico al monolito). Seed duplicado a propósito hasta E2. |
| Autenticación | Valida el access token HS256 del monolito (mismo secreto, emisor `ecosystem`), a mano con el resource server de Spring; sin login. El borde **no** valida: cada servicio se protege solo. |
| Contrato | `openapi/catalog.yaml` + `OpenApiContractTest`: lo escrito y lo expuesto no pueden divergir. |
| Caché | `@Cacheable` en la capa application, tipo `simple` (sin Redis en E1); un error de caché no tumba la lectura. |
| Respuesta | Igual que el monolito: montos como string, página con tope 100, `Cache-Control: private, max-age=60`, errores RFC 9457. |
| Kernel | `Text`, `Paged`, `PageResponse`, `Currencies`, `@ApiV1` y `ProblemFactory` copiados (no compartidos). |

## 5. Pruebas (todas ejecutadas)
| Nivel | Qué | Resultado |
|---|---|---|
| Servicio (`mvn verify`) | 39 tests: dominio, caso de uso, caché, controller (@WebMvcTest), JPA con PostgreSQL real (Testcontainers), integración con tokens reales (válido, ausente, vencido, otro secreto, otro emisor), contrato OpenAPI, ArchUnit/Taikai/NullMarked | Verde; cobertura dominio ≥90 %, application ≥80 %, infraestructura ≥60 %, api ≥70 % |
| e2e del lab 1 | Los 14 de Playwright, **sin copiarlos**, con `BASE_URL=http://localhost:8090` | 14/14 |
| e2e de la etapa | strangler, 401 sin token, conservación de `X-Request-Id`, paridad de JSON monolito↔servicio, rollback y vuelta, aislamiento de datos, aislamiento de fallas | 9/9 |
| Carga (k6, 20 usuarios, 30 s, con `sleep(0.1)`) | mismo listado por el borde | Monolito: mediana 4,4 ms, p95 10,1 ms; catalog-service: mediana 4,5 ms, p95 12,8 ms; 0 errores en ambos |

Lectura honesta del k6: es una prueba de **no degradación**, no de capacidad. El `sleep` fija el ritmo (~186 pet/s en los dos casos), así que no mide cuánto aguanta cada uno. La primera corrida tras levantar mostró p95 de 274 ms: es la JVM fría. La meta numérica real se mide en E2, cuando haya llamadas entre servicios.

## 6. Hallazgos durante la etapa
- El rol de base no puede llamarse igual que el schema: PostgreSQL lo antepone en `search_path` y Flyway guarda su historial ahí en el segundo arranque. Se usa `catalog_svc` y `default-schema: public`.
- La imagen del monolito no sirve la SPA (en Render es un Static Site): el borde la sirve desde el build del front.
- `ModuleTablesTest` en `Taskfile.yml` del lab 1 no existía (es `ModuleSchemasTest`); con `failIfNoSpecifiedTests=false` se omitía sin avisar. Corregido en commit aparte.

## 7. Riesgos
| Riesgo | Mitigación |
|---|---|
| El seed duplicado se desincroniza | Se elimina del monolito en E2; mientras tanto el test de paridad compara el JSON de ambos. |
| El secreto HS256 compartido | Aceptado en local; ADR-U4-003 fija la salida (RS256/JWKS en E5). |
| Un solo nginx es punto único de falla | Aceptado para el lab; en producción serían varias instancias del borde. |

## 8. Cómo operar
```
cd 03-microservicios/codigo
task spa && task images && task up        # http://localhost:8090
task e2e && task load
task rollback                             # el catalogo vuelve al monolito
task down
```
Cambiar el destino recrea solo el borde (`up -d --force-recreate --no-deps edge`); también sirve `nginx -s reload` si se edita la configuración dentro del contenedor.
