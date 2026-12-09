# Unidad 1 - Monolito eShop: decisiones de diseño y de código

Curso: Design Microservices Architecture with Patterns & Principles. Código en `codigo/` (Spring Boot 4.2 / Java 25), generado desde el archetype 2.5.1 del ecosistema, por capas.

## Qué hace
Catálogo de 9 productos, carrito por usuario (swn), checkout con validación y lista de pedidos. Datos en PostgreSQL (JPA + Flyway); el carrito y los pedidos sobreviven a un reinicio.

## Equivalencias con el curso (.NET)
| .NET | Acá |
|---|---|
| Blazor Server | Thymeleaf + htmx |
| EF Core InMemory + DbContext | puertos de salida + adaptadores JPA (PostgreSQL) |
| DataSeeder | constante en `InMemoryProductRepository` |
| DataAnnotations | Bean Validation (`CheckoutRequest`) + validación en el dominio |
| Aspire / ServiceDefaults | sin orquestador todavía; starters core, errors, observability |

## Decisiones
Ver tabla completa en `resumen-unidad.pdf` (sección 2). Resumen:
- Records inmutables que se validan solos en `domain/model`.
- La lógica del carrito vive en `ShoppingCart`, no en el acceso a datos ni en las páginas.
- Un caso de uso por intención, con puertos de entrada y salida; controllers solo traducen HTTP.
- Precio y nombre se copian al carrito al agregar (como el curso).
- El pedido guarda total y dirección, no las líneas (fiel al curso; limitación conocida).
- Si no hay usuario autenticado se usa `swn`.
- htmx para agregar al carrito; el resto con páginas y redirecciones.
- Cobertura por paquete como barrera: no se bajó el umbral (se agregaron tests).
- Las páginas reciben DTOs de vista de `api/response` (`ProductView`, `CartView`, `OrderView`...), nunca objetos de `domain.model`. Lo cuidan una regla ArchUnit (`viewsDoNotReceiveDomainModel`, solo ve llamadas directas) y un test de `MockMvc` que revisa el tipo real de cada atributo del modelo.

## Límites conocidos
- El checkout guarda el pedido y luego borra el carrito, sin atomicidad ni idempotencia: un doble envío del formulario puede crear dos pedidos del mismo carrito. Se corrige con la base de datos (unidad 2).
- El carrito lee, modifica y guarda sin control de concurrencia: dos "agregar" simultáneos del mismo usuario pueden perder una unidad.
- La cantidad de un ítem no tiene tope superior (solo se exige al menos 1).

## Documentos
- `diagrama/unidad-1-arquitectura.drawio|pdf|png`
- `starters-y-cobertura.pdf`: starters usados y qué le falta al ecosistema.
- `resumen-unidad.pdf`: ventajas, desventajas y lecciones.

## Verificado y no verificado
Verificado: 80 tests y chequeo de cobertura de JaCoCo, recorrido por HTTP. No verificado: navegador, Docker, Render, Grafana.
