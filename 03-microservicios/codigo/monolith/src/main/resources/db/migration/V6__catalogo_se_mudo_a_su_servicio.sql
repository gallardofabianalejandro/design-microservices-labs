-- El catalogo vive en catalog-service con su propia base; el monolito ya no lo lee ni lo escribe.
DROP SCHEMA IF EXISTS catalog CASCADE;
