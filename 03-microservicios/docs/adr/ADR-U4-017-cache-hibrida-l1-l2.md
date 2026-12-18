# ADR-U4-017 — Cache hibrida: L1 local por instancia + L2 compartido en Redis

**Estado:** aceptada (2026-12-18). Concreta la unidad 10; apoya ADR-U4-014 (lecturas) y ADR-U4-015 (escalado).

**Contexto.** Con varias instancias de catalog, una cache en memoria por instancia es rapida pero cada una puede mostrar un precio distinto tras un cambio. Una cache solo en Redis es coherente pero cada lectura paga un viaje de red. La unidad pide ver el costo y el limite de cada opcion.

**Decision.**
1. **Dos niveles.** L1 Caffeine en cada instancia (vencimiento `local-ttl`, tamano `local-max-size`) delante de L2 Redis compartido. Lo ofrece el starter de Redis del ecosistema (2.25.0) y se activa por propiedad: `app.infra.redis.cache.hybrid.enabled`.
2. **Invalidacion entre instancias por pub/sub de Redis.** Un `evict` o `clear` se publica en un canal y las otras instancias sacan la entrada de su L1. Una instancia ignora sus propios mensajes.
3. **Consistencia acotada.** Si se pierde un aviso de invalidacion, el L1 se corrige solo al vencer `local-ttl` (30 s por defecto). Ese tiempo es el limite de desactualizacion y se elige por negocio.
4. **Apagada por defecto en catalog.** Sin variables, catalog sigue con cache en memoria y sin Redis (`app.infra.redis.enabled=false`, health de Redis apagado: la cache es opcional y no debe tumbar la readiness). `compose.hybrid.yml` la enciende con dos instancias de catalog y un Redis con AOF.
5. **Cambio de precio como caso de uso.** `PUT /api/v1/products/{id}/price`, solo ADMIN (`@PreAuthorize`), invalida el detalle del producto y el listado. Un usuario sin rol recibe 403 (el starter de errores lo traduce desde 2.25.0).

**Alternativas.** Solo L1 (incoherente entre instancias); solo Redis (una ida y vuelta por lectura, y Redis pasa a ser camino critico de toda lectura); invalidar solo por TTL (simple, pero el precio queda viejo hasta 30 s).

**Hallazgo al implementarlo.** Spring Data Redis 4.x escribe en segundo plano por defecto: un `put` o `evict` puede volver antes de aplicarse y la lectura siguiente ve el valor viejo. Eso explicaba tests intermitentes de aislamiento de cache en el ecosistema. El starter ahora usa escrituras inmediatas (`app.infra.redis.cache.immediate-writes=true`). Sin eso, el `@CacheEvict` del cambio de precio no se notaba de forma confiable. Tambien se corrigio un `afterName` del starter que apuntaba a una clase de Boot 3.

**Verificacion.** `e2e/cache-hybrid.test.mjs` (con `task up-hybrid` y `task e2e-hybrid`): el cambio hecho en una instancia se ve en la otra en segundos sin esperar el L1; la entrada vive en Redis y se vacia al cambiar el precio; solo un ADMIN cambia precios. 3 de 3.

**Medicion (honesta).** k6 de 30 s con 5 usuarios sobre la maquina local, lecturas de catalogo: Redis solo, mediana 42 y 50 ms, p95 130 y 193 ms; hibrida, mediana 47 y 262 ms, p95 257 y 667 ms. La segunda corrida hibrida cayo sobre JVM recien recreadas y aun en calentamiento. **No hay diferencia atribuible a la estrategia**: el ruido de la maquina es mayor que el efecto. La ventaja de L1 (evitar el viaje a Redis y seguir leyendo si Redis cae) no se midio aca; el argumento de esta decision es de diseno y de correctitud, no de latencia. Para medirla hace falta una maquina quieta, mas usuarios y espera tras el arranque.

**Consecuencias.** Hay una ventana acotada de lectura vieja si falla el aviso. Mas piezas (Redis, canal). A cambio, lecturas locales y coherencia entre instancias en segundos.
