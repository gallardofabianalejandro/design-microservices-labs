# ADR-U4-003 — Validación del token con secreto HS256 compartido, con salida a RS256

**Estado:** reemplazada por ADR-U4-009 (2026-12-13).

**Contexto.** identity (en el monolito) emite access tokens HS256. catalog-service tiene que aceptarlos sin llamar a identity en cada petición.

**Decisión.** catalog-service valida el token localmente con el mismo secreto y el emisor esperado (`ecosystem`), usando el resource server de Spring (unas 15 líneas de configuración). Un refresh token no sirve como access token. Sin endpoints de login en el servicio.

**Por qué ahora y a mano.** Es el único servicio que valida; la opción `jwt-resource` del archetype se justifica con un segundo servicio (E3), no antes.

**Riesgo conocido.** Quien conoce el secreto puede **emitir** tokens, no solo validarlos: cada servicio nuevo amplía esa superficie. Por eso la salida es **RS256 con JWKS** (identity firma con la clave privada; los demás solo tienen la pública), prevista en E5 y evaluada antes de E3 si el número de servicios lo pide.

**Alternativas.** Delegar la validación en el borde (un servicio que se salta el borde queda abierto); llamar a identity en cada petición (acopla disponibilidad y suma latencia).
