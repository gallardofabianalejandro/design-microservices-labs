-- Cada modulo es dueno de su schema: catalog, basket, ordering e identity.
-- idempotency_keys y flyway_schema_history son infraestructura compartida y quedan en public.
CREATE SCHEMA IF NOT EXISTS catalog;
CREATE SCHEMA IF NOT EXISTS basket;
CREATE SCHEMA IF NOT EXISTS ordering;
CREATE SCHEMA IF NOT EXISTS identity;

ALTER TABLE IF EXISTS product SET SCHEMA catalog;
ALTER TABLE IF EXISTS cart SET SCHEMA basket;
ALTER TABLE IF EXISTS cart_item SET SCHEMA basket;
ALTER TABLE IF EXISTS shop_order SET SCHEMA ordering;
ALTER TABLE IF EXISTS order_item SET SCHEMA ordering;
ALTER TABLE IF EXISTS app_user SET SCHEMA identity;
