# ADR-U4-015 — Scale Cube: que eje usamos y como escalan los servicios con estado

**Estado:** aceptada (2026-12-18). Complementa ADR-U4-010 y ADR-U4-011.

**Contexto.** El Scale Cube de la unidad 9 describe tres formas de escalar: eje X (clonar la aplicacion detras de un balanceador), eje Y (partir por funcion, es decir microservicios) y eje Z (partir los datos por clave, p. ej. por cliente). Hay que decidir cuales aplican a este sistema y que pasa con los servicios que guardan estado (ordering con la saga y el outbox).

**Decision.**
1. **Eje X, siempre que el servicio sea sin estado local.** Los servicios no guardan sesion (el estado es el JWT y la base). La unidad de escalado midio 166 pet/s con una instancia y 335 con dos (1 CPU cada una) detras de nginx.
2. **Eje Y, ya aplicado.** catalog, basket, ordering, stock, payment, gateway y bff son servicios con su base; cada uno escala segun su propia carga.
3. **Eje Z, no se aplica.** Particionar los datos (p. ej. ordering por usuario) agrega ruteo por clave, rebalanceo y consultas entre particiones. Con una base por servicio y un volumen de laboratorio no hay un cuello que lo justifique; se revisa cuando una sola base no alcance aun con indices, cache y read replicas.
4. **El estado vive en la base, no en el proceso.** Un servicio con trabajo en segundo plano escala en X si cada trabajo se reclama con lease: el runner de la saga y el relay del outbox usan `FOR UPDATE SKIP LOCKED`, una expiracion de lease y control de version, asi que dos instancias se reparten el trabajo y si una muere otra retoma el suyo. Los efectos hacia otros servicios son idempotentes (clave por saga y paso).
5. **Failover del balanceador solo para llamadas con clave de idempotencia.** nginx reintenta el POST en la otra instancia (`proxy_next_upstream ... non_idempotent`) porque el checkout lleva `Idempotency-Key` y la clave vive en la base compartida.

**Alternativas.** Sticky sessions (ata el usuario a una instancia, no tolera su caida y esconde estado en el proceso); particionar por usuario desde ya (complejidad sin cuello que medir); cache local de estado de la saga (se pierde con la instancia).

**Consecuencias.** Se puede escalar ordering a N instancias y matar una en pleno checkout sin perder ni duplicar pedidos (e2e `ha-ordering.test.mjs`, `task up-ha` y `task e2e-ha`). El limite pasa a ser la base compartida: el siguiente paso de escalado es la lectura (ADR-U4-014), no la particion. El lease debe ser mayor que la duracion maxima de un paso; con un lease de 30 s la saga que quedo a medias tarda hasta ese tiempo en ser retomada.
