# ADR-U4-009 — Access token RS256 con JWKS; los servicios dejan de compartir secreto

**Estado:** aceptada (2026-12-13). Reemplaza a ADR-U4-003 (HS256 compartido).

**Contexto.** Con HS256 cualquier servicio que conoce el secreto puede emitir tokens. Con tres servicios y más por venir, la superficie crece. El análisis de 2026-12-13 (ver ANALISIS-ECOSISTEMA-Y-EVENT-DRIVEN) y la revisión de seguridad de E5 pidieron cerrar el modo HS256 en los servicios.

**Decisión.**
1. identity firma el access token con RS256 y publica solo la clave pública en `/.well-known/jwks.json` (cache público 5 min). Los demás servicios solo validan.
2. La clave privada es obligatoria en producción (`app.auth.signing-key.required=true`); sin ella identity no arranca. En local/test se genera al arrancar. El `kid` sale del thumbprint, igual en todas las réplicas.
3. El access token lleva `iss`, `aud`, `typ: at+jwt`, `sub`, `roles`, `jti`, `iat`, `exp`. Los servicios validan emisor y audiencia.
4. Rotación: el JWKS publica la clave actual y la anterior; se firma solo con la actual. Orden: publicar la nueva, esperar TTL del token + caché, firmar con la nueva, retirar la vieja.
5. El refresh token sigue HS256 y es de uso interno de identity; ningún otro servicio lo acepta.
6. Los servicios validan con el modo `resource` del starter de seguridad del ecosistema (ADR-016 del ecosistema); el decoder a mano actual es un puente que se borra.

**Consecuencias.** Un servicio comprometido ya no puede emitir tokens. Identity pasa a ser punto de arranque de la clave: no escalar a más réplicas sin PEM compartido. El JWKS se cachea en cada servicio y se refresca al ver un `kid` desconocido (probado por e2e al reiniciar identity).

**Fecha de baja del puente.** El decoder HS256/JWKS escrito a mano en catalog, basket y ordering se elimina al migrar a ecosistema 2.11.0.
