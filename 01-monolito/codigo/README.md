# eshop-monolith

Generado por `microservice-hexagonal-archetype` sobre `platform-parent` +
`platform-bom` (Spring Boot 4.2 / Java 25).

## Estructura

```
src/main/java/com.eshop.monolith
  domain/{model,port/in,port/out,exception}   Product, ShoppingCart (con version), CartItem, Order, ShippingAddress, AppUser; sin Lombok ni Spring
  application/usecase                          Catalog, Cart, Checkout (idempotente) y Auth (implementan los puertos de entrada)
  infrastructure/{persistence,security,config} adaptadores JPA sobre PostgreSQL, JWT/BCrypt y seguridad; esquema y catalogo por Flyway (V1..V4)
  api/{rest,request,response}                  controllers REST /api/v1 y /api/auth, DTOs y manejo de errores RFC 9457
frontend/                                      SPA Angular 22 (Static Site en Render): productos, carrito, checkout, pedidos, login
openapi/openapi.yaml                           contrato de la API escrito a mano (OpenApiContractTest lo compara con lo que expone el codigo)
e2e/                                           Playwright: front + API + PostgreSQL reales
```

Unidad 1 del curso "Design Microservices Architecture with Patterns & Principles", evolucionada a **3 capas**: SPA estatica
(Angular) + API stateless (`/api/v1`, JWT) + PostgreSQL. Los datos sobreviven a un reinicio. Cada usuario tiene su carrito y sus
pedidos (el usuario sale siempre del token). Convenciones de la API: errores `application/problem+json` con `errorCode` estable,
montos como string decimal, paginacion `page`/`size` (max 100), `ETag` + `If-Match` obligatorio en el carrito (428 sin el header,
412 si esta desactualizado, 409 ante escritura concurrente) e `Idempotency-Key` (UUID) obligatorio en `POST /api/v1/orders`
(201 la primera vez, 200 + `Idempotency-Replayed` al reintentar, 422 si se reusa con otra direccion). Las decisiones estan en
`../RESUMEN-DECISIONES.md`.

## Arrancar

```bash
task run          # perfil local + dependencias de compose.yml (spring-boot-docker-compose)
task run_tc       # alternativa: dependencias vía Testcontainers (TestApplication)
task test         # formatea (Spotless) y corre todo, incluido ArchitectureTest
```

Sin Task instalado: `make run`, `make test`, `make format`. `/actuator/health` debe responder `UP`.

## Qué trae el entorno

| Archivo | Para qué |
|---|---|
| `.platform.json` | Manifiesto: capacidades, paquete, imagen. Permite regenerar/auditar drift |
| `Taskfile.yml` / `Makefile` | Comandos comunes (`IMAGE_NAME` configurable en `build_image`/`push_image`) |
| `compose.yml` | Dependencias locales según capacidades |
| `src/test/.../TestcontainersConfig` | Mismas dependencias para tests (`@ServiceConnection`) |
| `ArchitectureTest` | ArchUnit + Taikai: hexagonal, sin `@Autowired` en campos, sin ciclos |
| `deployment/base` | kustomize (ConfigMap, Deployment no-preemptible, Service) |
| `render.yaml` | Blueprint de Render para pruebas (usa `PORT`) |
| `.github/workflows/ci.yml`, `renovate.json`, `.sdkmanrc`, `.mise.toml` | CI, actualización de dependencias, JDK+Maven (`.sdkmanrc` para Linux/Mac con SDKMAN, `.mise.toml` para Windows con mise) |

Cobertura JaCoCo por capa (domain 90 / application 80 / infrastructure 60 / api 70) en modo advertencia
(`haltOnFailure=false`): pasar a `true` cuando el servicio tenga cobertura real.

**Dependencias del ecosistema:** `platform-parent`, el BOM y los starters se leen de GitHub Packages (privado). Definir `GH_PACKAGES_USER` y `GH_PACKAGES_TOKEN` (token clasico con `read:packages`); `.mvn/settings.xml` ya trae el repositorio. Detalle en `docs/PUBLICAR_Y_CONSUMIR.md` del monorepo del ecosistema.

**JDK en Windows (sin WSL):** instalar [mise](https://mise.jdx.dev) (`winget install jdx.mise`) y correr
`mise install` en la raíz del servicio. En IntelliJ 2026.1+ el plugin
[Mise](https://plugins.jetbrains.com/plugin/24904-mise) debería fijar el SDK del proyecto desde la config
de mise. Sin probar todavía: si no detecta `.mise.toml` (con punto), elegir el JDK a mano en
Project Structure → SDK (`%LOCALAPPDATA%\mise\installs\java\`).

**Autenticacion (`jwt-auth`):** si se genero con esa capacidad, `POST /api/auth/login` devuelve el access token en el cuerpo y el refresh token en la cookie `refresh_token` (HttpOnly, SameSite=Strict, Path=/api/auth). `POST /api/auth/refresh` exige esa cookie y el header `X-Requested-With`. `GET /api/auth/me` y el resto de `/api/**` piden `Authorization: Bearer`. `POST /api/auth/register` solo existe con `app.auth.registration-enabled=true` (activo en el perfil `local`). Fuera de `local` definir `JWT_SECRET` (minimo 32 bytes): en Render lo genera el blueprint; en Kubernetes sale del Secret `<servicio>-secrets` (clave `JWT_SECRET`), que no se versiona: `kubectl create secret generic <servicio>-secrets --from-literal=JWT_SECRET="$(openssl rand -base64 48)"`. Con `persistence`, el mismo Secret lleva tambien `DB_USERNAME` y `DB_PASSWORD` (`--from-literal=DB_USERNAME=... --from-literal=DB_PASSWORD=...`): sin ellos el servicio usaria los defaults de desarrollo.

**Front Angular:** vive en `frontend/` (Angular 22, Tailwind 4, Vitest) y **se despliega aparte** de la API (Static Site en Render); el jar de la API no lo incluye. Necesita Node >= 22.22 o 24.15. Desarrollo con recarga en vivo: backend en el puerto 8080 (perfil `local`) y en otra terminal `cd frontend && npm start`, que sirve en `http://localhost:4200` y reenvia `/api` al backend (`proxy.conf.json`). Tests: `npm test`; build: `npm run build` (queda en `dist/frontend/browser`). En esta ruta `npm`/`npx` fallan por el `&` (los scripts de `.cmd`): ejecutar `node node_modules/@angular/cli/bin/ng.js <comando>`. El access token vive solo en memoria y la sesion sobrevive al reload por la cookie de refresh. La autenticacion esta aislada en `AuthService` y los interceptores. Si la API tarda en responder (servicio gratuito dormido) se muestra el aviso "el servidor se esta despertando" (`ApiStatusService`). El diseno (verde y turquesa, claro y oscuro con boton de tema) vive como tokens de color en `frontend/src/styles.css`. Un 403 de la API lleva a `/forbidden` y un 5xx al cargar datos a `/server-error` (`errorPageInterceptor`). No uses `/error` como ruta de Angular: es la ruta interna de Spring.

## Observabilidad opcional (Grafana, Loki, Tempo, Prometheus)

La telemetria esta apagada por defecto. `OBSERVABILITY_ENABLED=true` enciende a la vez metricas, trazas y logs por OTLP.

| Destino | Como se arranca | Que hace falta |
|---|---|---|
| **Grafana local** (profile `observability` del compose) | `task run_obs` | Docker. Grafana en http://localhost:3000 (admin / admin) |

`task obs_up` / `task obs_down` suben y bajan solo la pila local; las demas dependencias siguen.

Por defecto la telemetria esta **apagada**: `OBSERVABILITY_ENABLED=true` la enciende.
- Los logs salen por el appender de logback de `logback-spring.xml`; el starter de observabilidad le entrega la instancia de OpenTelemetry al arrancar (tambien con `spring.main.lazy-initialization`).

## Agregar un starter

Ver `catalog.json` en la raíz del monorepo `spring-boot-ecosystem-4x` para la
lista completa de starters disponibles y su prefijo de properties. Agregar la
dependencia al `pom.xml` (sin versión — la resuelve `platform-bom`) y las
properties bajo `app.infra.<starter>.*` en `application.yml`.

### Si el servicio consume mensajería

Este esqueleto es REST-only: no genera ningún listener. Al agregar
`kafka-spring-boot-starter` o `pubsub-spring-boot-starter`, el listener NO se
escribe a mano — se extiende la clase base del starter
(`AbstractIdempotentKafkaListener<T>` / `AbstractIdempotentPubsubListener<T>`),
que ya resuelve idempotencia, deserialización, MDC, ack/nack y el manejo de
error. La subclase implementa solo `handle(...)` y `payloadType()`, y delega en
el caso de uso de `application/usecase` — nunca lleva lógica de negocio, igual
que un controller. Ver el README del starter correspondiente.

## Agregar una entidad (CRUD completo)

```bash
task new_entity -- Alumno nombre:String edad:Integer email:String? fechaIngreso:LocalDate
# o sin Task: java tools/NewEntity.java Alumno nombre:String edad:Integer
```

Genera dominio, casos de uso, REST paginado (`/api/v1/alumnos`), JPA + migración Flyway (con `persistence`) y pruebas.
Tipos: String, Integer, Long, BigDecimal, Boolean, LocalDate, Instant, UUID; `?` al final = opcional; `--path=cursos` cambia el endpoint.
No pisa archivos existentes. Después: `task format` y `task verify`.

## Pedidos `.http` para probar el servicio

La carpeta `http/` trae pedidos listos para IntelliJ (cliente HTTP integrado; tambien sirve la extension REST Client de VS Code, sin los scripts de guardado de token). Elegir el entorno `local` y apretar el boton verde de cada pedido.

- `http/api.http`: salud, OpenAPI y el CRUD de ejemplo. Guarda el id creado en `{{itemId}}`.
- `http/auth.http` (solo con `jwt-auth`): registro, login, `me`, refresh y logout. El login guarda el token en `{{token}}`.
- `http/http-client.env.json`: direccion y usuario de prueba del entorno `local`.

Orden: arrancar el servicio (perfil `local`), correr registro y login, despues el resto.

## Perfiles, Flyway y login

| Perfil | Flyway | Login |
|---|---|---|
| `local` | carga `db/migration` + `db/seed` (datos de ejemplo, repetible e idempotente) y permite `clean` | se puede apagar |
| `test` | solo `db/migration` (sin datos de ejemplo) | segun la prueba |
| `production` | solo `db/migration`; `clean` prohibido; la validacion sigue activa | **no se puede apagar** |

- Datos de ejemplo: `src/main/resources/db/seed/R__seed_sample_item.sql`. Agregá los tuyos en esa carpeta (solo con perfil local).
- Rehacer la base local: `task db_reset`.
- Apagar el login (solo desarrollo): `AUTH_ENABLED=false` o `app.auth.enabled=false`. La API queda abierta y no existen `/api/auth/*`.
  Con el perfil `production` o `prod` el servicio **no arranca** si el login está apagado.

## Arquitectura
- `task arch_check`: capas y limites, sin IA. Los mismos tests corren en `task verify`.
- `task arch_review`: `arch_check` y despues el agente `arch-reviewer` (requiere Claude Code, consume tokens).

## Pruebas de punta a punta (Playwright)

Recorren la tienda en un navegador con front, API y PostgreSQL reales: acceso y sesion, catalogo, carrito, checkout, pedido y mis pedidos, mas dos pestañas modificando el carrito (412) y el reintento de un checkout cuya respuesta se pierde (no duplica el pedido). Levantan solas la API en el puerto 8089 (perfil local; Docker Desktop tiene que estar corriendo para el postgres de `compose.yml`) y el front con `ng serve` en el 4300, que reenvia `/api` a la API igual que la regla de rewrite de Render. Si el Node del sistema es viejo para Angular 22, apuntar `NODE_FRONT` a un Node 24. No forman parte de `mvn verify`.

```powershell
cd e2e
npm install
npm run install-browsers
npm test              # sin ventana
npm run test:ver      # viendo el navegador
npm run ui            # modo interactivo, paso a paso
npm run report        # informe de la ultima corrida
```

Para verlas despacio: `$env:SLOW_MO=800; npm run test:ver`.
Usar los scripts de `npm run`: `npx` falla en esta ruta porque tiene un `&`.

## Arrancar desde el IDE

Perfil activo `local` con Docker corriendo (el postgres de `compose.yml` arranca solo). En `local` el registro esta abierto: crear una cuenta desde el front (`/register`).

## Módulos, cache y escalado

- Módulos `catalog`, `basket`, `ordering`, `identity` y `shared` (Spring Modulith): se llaman solo por `domain.model` y `domain.port.in`. Cada uno tiene su schema en PostgreSQL (migración V5).
- El catálogo se cachea 5 minutos (`CACHE_TTL`). En memoria por defecto; Redis con `CACHE_TYPE=redis`, `REDIS_HOST` y `REDIS_PORT`. Si Redis falla se lee de la base.
- Para ver la cache en los logs: `LOGGING_LEVEL_ORG_SPRINGFRAMEWORK_CACHE=TRACE` (solo para diagnosticar).
- Escalado: ver la sección siguiente.

## Escalado en local (nginx + k6)

```bash
task scale_up                     # nginx + 2 instancias en http://localhost:8088
task load                         # carga con k6 (VUS=40 DURATION=60s WARMUP_SECONDS=60)
LB=hash task scale_up             # round-robin | least-conn | ip-hash | ponderado | hash | una
API_CPUS=1.0 task scale_up        # escalado vertical (por instancia; por defecto 0.5)
task scale_down
```

Usa la imagen publicada `gallardofabian/eshop-monolith:latest`. Resultados en `../RESUMEN-DECISIONES.md`.

## Arrancar con AOT cache (Java 25)

```powershell
.\run-aot.ps1               # API en http://localhost:8080; Ctrl+C para detener
.\run-aot.ps1 -Port 8090
.\run-aot.ps1 -Reconstruir
```

La primera vez (o si cambió el código) empaqueta y entrena la caché; las siguientes arrancan directo. No sirve para el botón Run del IDE, que usa carpetas de clases.
Medido en la máquina de desarrollo (mediana de 5, con ruido): sin nada 12,2 s, 36 s de CPU y 207 MB; con AOT más C1 4,6 s, 7,8 s de CPU y 191 MB.

## Desplegar en Render (con base de datos)

`render.yaml` crea tres recursos: el Static Site `eshop-front` (la SPA), el web service `eshop-monolith` (la API, imagen de Docker Hub) y la base `eshop-db` (PostgreSQL free, vence a los 30 dias). El esquema y los 9 productos los crea Flyway al arrancar. El navegador solo habla con el Static Site: su regla de rewrite reenvia `/api/*` a la API (para el navegador es el mismo origen, la cookie de refresh funciona y no hace falta CORS). La regla apunta a `https://eshop-monolith-q5eb.onrender.com`: si Render le asigna otra URL a la API (nombre tomado), corregir `destination` en `render.yaml`. Limite de la cuenta: una sola base free por cuenta.

1. Publicar la imagen: `docker login` y `task push_image` (sube `gallardofabian/eshop-monolith:0.1.0-SNAPSHOT` y `latest`; el repositorio tiene que ser publico en Docker Hub).
2. En Render: **New > Blueprint**, elegir el repo `design-microservices-labs` y la ruta `01-monolito/codigo/render.yaml`. Render crea la base y el servicio y conecta `DB_*` solo.
3. Esperar el primer deploy (la JVM en el plan free tarda 2 a 4 minutos) y abrir la URL del Static Site `eshop-front` (`https://eshop-front.onrender.com`).
4. Crear una cuenta desde `/register` (el blueprint deja `APP_AUTH_REGISTRATION_ENABLED=true` para el lab). `JWT_SECRET` lo genera Render.
5. La primera visita tras 15 min sin uso tarda ~1 minuto en responder (la API duerme): el front muestra el aviso de que el servidor se esta despertando.
6. Version nueva de la API: `task push_image` y **Manual Deploy > Deploy latest reference** en `eshop-monolith`. Del front: Manual Deploy en `eshop-front`.

Cuando la base free venza: crear otra en Render (o pasar a un plan pago) y apuntar el servicio a ella; Flyway recrea todo.
