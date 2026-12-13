# SDD-U4-E5 — Identity firma RS256 y publica JWKS

Estado: implementado y probado en local (Docker Compose). Render no cambia. Decisión: ADR-U4-009.

## 1. Problema
Hasta E4 los cuatro procesos compartían un secreto HS256: cualquiera que lo conociera podía emitir tokens y cada servicio podía falsificar los de los demás.

## 2. Alcance
- identity (el monolito de `03`) firma el access token con RS256 y publica la clave pública en `/.well-known/jwks.json`.
- catalog, basket y ordering validan con ese JWKS; ya no necesitan ningún secreto. El refresh token sigue HS256 y es interno de identity.
- Despues (mismo dia): los tres decoders a mano se reemplazaron por el modo `resource` del starter `security` 2.11.0; el puente HS256 desaparece de los servicios.

## 3. Diseño
| Pieza | Decisión |
|---|---|
| Token | claims `iss`, `aud=eshop-api`, `sub`, `roles`, `jti`, `iat`, `exp`; header `typ: at+jwt` y `kid` = thumbprint de la clave |
| Clave | PEM PKCS#8 en `SIGNING_KEY`; en production es obligatoria (sin ella no arranca); en local/test se genera una |
| JWKS | clave actual + clave pública anterior (`SIGNING_KEY_PREVIOUS_PUBLIC`), cache público de 5 min |
| Rotación | los servicios vuelven a pedir el JWKS cuando ven un `kid` desconocido; no hace falta reiniciarlos |
| Validación en servicios | Nimbus (`DefaultResourceRetriever` 2 s) + validadores de vencimiento, issuer, `typ` y audiencia; sin `RestTemplate` |
| Puente | si `jwks-uri` está vacío se usa HS256 (solo para local/test); se elimina con 2.11.0 |
| Login/refresh | ignoran un Bearer vencido que el cliente todavía mande |

## 4. Pruebas
| Nivel | Qué prueba |
|---|---|
| identity (67) | firma y claims, `kid`, audiencia y `typ` incorrectos, PEM obligatorio en production, rotación con clave anterior, JWKS publicado |
| catalog 54 / basket 76 / ordering 57 | JWKS servido por un HTTP real: acepta RS256 válido; rechaza clave ajena, `typ`, issuer, audiencia, vencido y HS256 |
| e2e (18 pasan, 1 omitido) | RS256 con `kid`; los tres servicios aceptan el token; HS256 con el secreto viejo da 401; rotación reiniciando identity |
| Playwright 14/14, k6 | p95 11 ms, 0 % de errores por el borde |

## 5. Qué mejora y qué todavía no
| Mejora | Todavía no |
|---|---|
| Solo identity puede emitir tokens | ~~Los tres decoders copiados~~ (resuelto: los servicios usan el modo `resource` del starter 2.11.0) |
| Rotación sin reiniciar servicios | La clave se guarda en una variable de entorno, no en un gestor de secretos |
