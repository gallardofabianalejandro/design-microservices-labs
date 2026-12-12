-- Los pedidos viven en ordering-service con su propia base; el monolito queda solo con identity.
DROP SCHEMA IF EXISTS ordering CASCADE;
DROP TABLE IF EXISTS public.idempotency_keys;
