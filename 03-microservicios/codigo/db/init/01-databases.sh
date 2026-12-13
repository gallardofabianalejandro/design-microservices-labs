#!/bin/sh
# El rol no se llama como el schema (catalog): PostgreSQL lo pondria primero en el search_path y Flyway guardaria su historial ahi.
# Una instancia de PostgreSQL, seis bases y seis usuarios: cada servicio solo entra a la suya.
set -e
psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres <<SQL
CREATE ROLE eshop LOGIN PASSWORD '$ESHOP_DB_PASSWORD';
CREATE ROLE catalog_svc LOGIN PASSWORD '$CATALOG_DB_PASSWORD';
CREATE ROLE basket_svc LOGIN PASSWORD '$BASKET_DB_PASSWORD';
CREATE ROLE ordering_svc LOGIN PASSWORD '$ORDERING_DB_PASSWORD';
CREATE ROLE stock_svc LOGIN PASSWORD '$STOCK_DB_PASSWORD';
CREATE ROLE payment_svc LOGIN PASSWORD '$PAYMENT_DB_PASSWORD';
CREATE DATABASE eshop OWNER eshop;
CREATE DATABASE catalog OWNER catalog_svc;
CREATE DATABASE basket OWNER basket_svc;
CREATE DATABASE ordering OWNER ordering_svc;
CREATE DATABASE stock OWNER stock_svc;
CREATE DATABASE payment OWNER payment_svc;
REVOKE CONNECT ON DATABASE eshop FROM PUBLIC;
REVOKE CONNECT ON DATABASE catalog FROM PUBLIC;
REVOKE CONNECT ON DATABASE basket FROM PUBLIC;
REVOKE CONNECT ON DATABASE ordering FROM PUBLIC;
REVOKE CONNECT ON DATABASE stock FROM PUBLIC;
REVOKE CONNECT ON DATABASE payment FROM PUBLIC;
SQL
