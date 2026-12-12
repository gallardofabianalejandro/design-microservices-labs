# ADR-U4-007 — basket-service es dueño del carrito, con base propia y tipos propios en ordering

**Estado:** aceptada.

**Contexto.** Ordering importaba las clases del carrito. Con el carrito en otro proceso esa dependencia de código sería un acoplamiento oculto (monolito distribuido).

**Decisión.**
1. basket-service es el único que lee y escribe el schema `basket` (rol `basket_svc`, base propia). El monolito la elimina (`V7`).
2. Ordering define sus tipos (`CartSnapshot`, `OrderLine`) y un puerto `CartClient`; el contrato entre servicios es el JSON del carrito, no una clase compartida (como con el catálogo, ADR-U4-004).
3. El kernel (`Text`, `Paged`, errores) sigue copiado, no compartido (ADR-U4-002).
4. Basket valida el JWT por su cuenta (HS256 compartido, ADR-U4-003); es el segundo servicio con la misma configuración, la señal que llevó la opción `jwt-resource` al archetype (hecha: ADR-015 del ecosistema).

**Alternativas.** Dejar el carrito en el monolito y solo separar pedidos (el carrito es lo que más cambia y escala distinto); jar compartido con el modelo (acopla los despliegues).

**Consecuencias.** El color de la línea del pedido ya no viene del carrito (se fija en un valor por defecto); es un dato que el carrito de la unidad 1 nunca ofreció elegir. Se repite código de seguridad y de adaptadores HTTP entre servicios: se extrae al ecosistema cuando haya un tercer uso (propuesta E3b).
