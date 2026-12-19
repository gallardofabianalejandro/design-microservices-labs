# Unidad de datos (clases 78 a 88) — Patrones y principios de gestión de datos

Mapa del temario contra lo que hace este laboratorio. No requiere código nuevo: lo que el lab ya implementa se señala y lo que no se implementó se dice.

| Clase | Tema | En el laboratorio |
|---|---|---|
| 78-79 | Database per service y por qué no compartir base | Hecho: 5 servicios con base y rol propios (catalog_svc, basket_svc, ordering_svc, stock_svc, payment_svc); el rol no entra a otras bases. ADR-U4-002. |
| 80 | Shared database como anti-patrón y polyglot persistence | Criterio documentado acá. El lab usa PostgreSQL en todos los servicios y Redis como caché en catalog; Mongo existe como starter del ecosistema pero ningún servicio del lab lo usa. |
| 81 | Relacional contra NoSQL (documento, clave-valor, grafo, columnas) | Criterio documentado acá (ficha). Clave-valor probado con Redis (caché y KeyValueStore del ecosistema); documento con el adaptador Mongo del ecosistema, solo en tests del starter; grafo y columnas no se probaron. |
| 82 | Cuándo usar cada una y cómo elegir base; teorema CAP | Criterio acá. CAP visto en el lab: la caché híbrida acepta ver un precio viejo hasta 30 s a cambio de disponibilidad (ADR-U4-017); la saga es consistente al final (ADR-U4-011). |
| 83 | Un solo servidor de base con bajo rendimiento | Medido parcialmente: consulta por ids contra N+1 (ADR-U4-014) y caché. Réplica de lectura evaluada y no implementada: una máquina no la mide (ADR-U4-015). |
| 84 | Particionado de datos: horizontal, vertical y funcional | Funcional: ya es la partición por servicio. Horizontal y vertical: no implementados; criterio acá. |
| 85-87 | Sharding, ejemplo de Tinder y arquitectura con sharding | No implementado. Criterio y límites acá. El eje Z del Scale Cube se descartó con motivo en ADR-U4-015. |
| 88 | Consultas entre servicios y escrituras sobre una base distribuida | Hecho: composición por ids y BFF, read model de ventas (ADR-U4-014); escrituras con saga y compensación (ADR-U4-011). |

## Ref card
| Pieza | Qué resuelve | Qué todavía no | Imprescindible |
|---|---|---|---|
| Base por servicio | Cada equipo cambia su esquema sin romper a otros; un fallo de base no tumba a todos | Los JOIN entre servicios desaparecen: hay que componer o replicar | Sí en microservicios |
| Base compartida | Simple: JOIN y transacciones únicas | Acoplamiento por datos: un cambio de tabla rompe a otros | No: es el anti-patrón |
| Polyglot persistence | La herramienta justa por tipo de dato | Más tecnologías que operar, respaldar y saber | Solo si un servicio lo necesita de verdad |
| Particionado y sharding | Pasa el techo de una sola base en datos y escrituras | Consultas cruzadas, rebalanceo y transacciones entre shards | No hasta que índices, caché y réplicas no alcancen |

## Fichas
### Database per service
- **Beneficios:** Bajo acoplamiento y despliegue independiente.
- **Lo que NO mejora:** No resuelve consultas ni transacciones entre servicios.
- **Cuándo sí:** Cada servicio es dueño de sus datos.
- **Cuándo no:** Si dos servicios cambian siempre juntos: quizá son uno.
- **¿Imprescindible?:** Sí en microservicios.
- **Prerrequisitos:** Un rol de base por servicio; composición de lecturas y saga para escrituras.
- **Costo:** Más bases que operar; sin JOIN entre servicios.
- **En el lab:** Cinco bases y cinco roles en db/init/01-databases.sh; ADR-U4-002.

### Relacional contra NoSQL y CAP
- **Beneficios:** Relacional: transacciones y consultas flexibles. Clave-valor: velocidad. Documento: esquema flexible. Grafo: relaciones profundas. Columnas: escrituras masivas y analítica.
- **Lo que NO mejora:** Cambiar de motor no arregla un modelo mal pensado.
- **Cuándo sí:** Elegir por patrón de acceso, no por moda. CAP: ante una partición de red hay que elegir consistencia o disponibilidad.
- **Cuándo no:** Si PostgreSQL alcanza: es la opción más simple.
- **¿Imprescindible?:** No: PostgreSQL cubre casi todo el lab.
- **Prerrequisitos:** Conocer el patrón de acceso y la consistencia que tolera el negocio.
- **Costo:** Otro motor que operar y respaldar.
- **En el lab:** Redis como caché y L2 en catalog; PostgreSQL en el resto. La caché híbrida elige disponibilidad con ventana de 30 s.

### Particionado y sharding
- **Beneficios:** Pasa el techo de una base: más datos y más escrituras repartidas por clave.
- **Lo que NO mejora:** Complica consultas entre shards, transacciones y el rebalanceo al agregar nodos; una mala clave crea shards calientes.
- **Cuándo sí:** Cuando índices, caché, réplicas de lectura y partición nativa ya no alcanzan.
- **Cuándo no:** Antes de medir: es el último recurso.
- **¿Imprescindible?:** No.
- **Prerrequisitos:** Una clave de reparto estable y uniforme (por ejemplo el usuario) y un plan de rebalanceo.
- **Costo:** Alto: complejidad de consulta, operación y migración.
- **En el lab:** No implementado. Se explica el criterio; el eje Z se descartó en ADR-U4-015.

## Repaso para entrevista
1. **¿Por qué no una base compartida si es más simple?** Acopla por datos: un cambio de tabla rompe a otros equipos y se pierde el despliegue independiente. Es un monolito distribuido. _Evidencia: ADR-U4-002; roles sin acceso cruzado._
2. **¿Cómo elegís la base de un servicio?** Por patrón de acceso y consistencia que tolera el negocio. PostgreSQL por defecto; clave-valor para velocidad; documento si el esquema varía; grafo solo con relaciones profundas. _Evidencia: El lab usa PostgreSQL y Redis; Mongo, grafo y columnas no se probaron._
3. **Explicá CAP con un ejemplo tuyo** Ante una partición hay que elegir entre consistencia y disponibilidad. La caché híbrida elige disponibilidad: puede mostrar un precio viejo hasta 30 s. La saga es consistente al final, no al instante. _Evidencia: ADR-U4-017 y ADR-U4-011._
4. **Una base lenta: ¿qué hacés antes de shardear?** Medir; índices; evitar N+1; caché; read model; réplica de lectura; partición nativa. Sharding es el último recurso. _Evidencia: Consulta por ids rinde unas 5 veces más (ADR-U4-014). La réplica y el sharding no se midieron._
5. **¿Cómo se parte una tabla?** Horizontal: filas por rango o clave; vertical: columnas a otra tabla; funcional: por servicio. Lo primero que se aplica es la funcional. _Evidencia: Funcional ya hecho; horizontal y vertical no implementados._
6. **Sharding: qué clave y qué riesgos** Una clave estable y uniforme, como el usuario. Riesgos: shards calientes, consultas entre shards, rebalanceo. _Evidencia: No implementado: explicarlo como criterio, no como experiencia._
7. **¿Cómo hacés una consulta que cruza servicios, o una escritura?** Consulta: composición por ids o read model con eventos. Escritura: saga con compensaciones, sin transacción distribuida. _Evidencia: ADR-U4-014 y ADR-U4-011._

## Qué no se hizo
- Particionado nativo de PostgreSQL, sharding y réplica de lectura: sin implementar ni medir.
- Mongo, grafo y columnas: solo como criterio; Mongo existe como starter del ecosistema pero ningún servicio del lab lo usa.
