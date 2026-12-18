# Repaso para entrevista — unidad 1 (monolito eShop)

## 1. ¿Por qué separar el front en una SPA con API REST stateless?
**Dónde está:** Etapa 2

**Respuesta en 30 segundos:** El front se despliega y escala solo, cuesta casi nada y se puede reemplazar sin tocar la API; la API sirve también a otros clientes. Hay un contrato OpenAPI entre los dos.

**Alternativa descartada:** Seguir con páginas del servidor: la presentación queda pegada al backend y no se puede servir a un móvil.

**Evidencia:** Un test falla si el código expone operaciones distintas al openapi.yaml.

**Repregunta trampa:** ¿Y el costo? (Una capa más y un contrato que mantener).

## 2. Mismo origen con rewrite de /api/* en vez de CORS
**Dónde está:** Etapa 2

**Respuesta en 30 segundos:** La cookie de refresh es SameSite=Strict y onrender.com está en la Public Suffix List: front y API en subdominios distintos no la comparten. Con el rewrite el navegador ve un solo origen.

**Alternativa descartada:** CORS con cookie SameSite=None: documentada como alternativa.

**Evidencia:** Probado a mano en Render. La latencia extra del proxy no se midió.

**Repregunta trampa:** ¿Qué perdés? (Un salto de proxy; no medido).

## 3. Dónde guardás el JWT
**Dónde está:** Etapa 2

**Respuesta en 30 segundos:** Access token en memoria y refresh en cookie HttpOnly: un XSS no puede leer el token y el reload no pierde la sesión.

**Alternativa descartada:** localStorage: legible por cualquier script inyectado.

**Evidencia:** Tests de la API con login y refresh; e2e de Playwright.

**Repregunta trampa:** ¿Y CSRF con la cookie? (SameSite=Strict en el refresh).

## 4. Dos pestañas modifican el carrito a la vez
**Dónde está:** ETag/If-Match con @Version

**Respuesta en 30 segundos:** Control de concurrencia optimista: 428 sin el header, 412 si está viejo, 409 si chocan al mismo instante; el front recarga el estado vigente.

**Alternativa descartada:** Último gana en silencio: pierde cambios sin avisar.

**Evidencia:** Tests de la API contra PostgreSQL real.

**Repregunta trampa:** ¿Por qué no un lock pesimista? (Bloquea y no escala; el conflicto es raro).

## 5. Reintentar un checkout sin duplicar el pedido
**Dónde está:** Idempotency-Key

**Respuesta en 30 segundos:** La clave, el pedido y el borrado del carrito van en una sola transacción; reintentar devuelve el mismo pedido (200). La misma clave con otra dirección se rechaza (422) por huella SHA-256.

**Alternativa descartada:** Confiar en que el cliente no reintenta.

**Evidencia:** Test de reintento y de clave reutilizada. Hallazgo: el store del starter no sobrevivía a un reinicio; se instanció JdbcIdempotencyStore a mano.

**Repregunta trampa:** ¿Cuánto dura la clave? (Persistida en base, no en memoria).

## 6. PUT con cantidad absoluta en el carrito
**Dónde está:** Diseño de API

**Respuesta en 30 segundos:** Repetirlo da el mismo resultado: es idempotente por diseño; agregar es dejar en N+1.

**Alternativa descartada:** POST que suma: repetirlo suma dos veces.

**Evidencia:** Tests de la API.

**Repregunta trampa:** ¿Qué cambia para el front? (Debe leer la cantidad actual antes de agregar).

## 7. Errores y montos en la API
**Dónde está:** RFC 9457, string decimal

**Respuesta en 30 segundos:** Errores con errorCode estable (el front decide por código, no por texto); montos como string decimal para no perder precisión; paginación con tope de 100.

**Alternativa descartada:** Mensajes de texto libre y double para dinero.

**Evidencia:** Contrato OpenAPI y tests.

**Repregunta trampa:** ¿Por qué string y no número? (Los float de JSON pierden precisión).

## 8. Monolito modular: qué lo hace modular de verdad
**Dónde está:** Etapa 3

**Respuesta en 30 segundos:** Módulos que se hablan solo por domain.model y domain.port.in, un schema por módulo y reglas ArchUnit que fallan el build si se rompe.

**Alternativa descartada:** Paquetes sin reglas: se erosionan.

**Evidencia:** Barreras ArchUnit y Taikai activas; JaCoCo frenó el build con 89% y se agregaron tests, no se bajó el umbral.

**Repregunta trampa:** ¿Cómo lo partís después? (El límite de módulo es el corte del strangler).

## 9. Caché con Redis y qué pasa si cae
**Dónde está:** Etapa 3

**Respuesta en 30 segundos:** La caché vive en la capa application; si Redis cae se lee de la base y la salud sigue UP.

**Alternativa descartada:** Fallar la petición si la caché falla.

**Evidencia:** Probado con PostgreSQL y Redis reales; en Render con Key Value gratis y timeouts de 5 s.

**Repregunta trampa:** ¿Qué invalida la caché? (Escrituras del propio servicio; con varias instancias aparece la ventana, ver unidad 4).

## 10. Escalado horizontal con balanceador
**Dónde está:** Etapa 4

**Respuesta en 30 segundos:** Varias instancias iguales detrás de nginx; el servicio es stateless (el usuario sale del token) y el estado vive en la base.

**Alternativa descartada:** Subir la máquina (escalado vertical): techo físico.

**Evidencia:** compose.scale.yml con 2 instancias. En Render exige plan pago, por eso solo local.

**Repregunta trampa:** ¿Qué rompe el escalado? (Estado en memoria de la instancia).

## Qué NO se verificó
- Persistencia de los datos previos a V5 en Render, latencia del rewrite, arranque en frío y Grafana.
