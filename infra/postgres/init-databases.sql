-- Creates one isolated PostgreSQL database per domain microservice (Database-per-Service rule).
CREATE DATABASE auth_db;
CREATE DATABASE user_db;
CREATE DATABASE catalog_db;
CREATE DATABASE inventory_db;
CREATE DATABASE order_db;
CREATE DATABASE payment_db;
CREATE DATABASE shipping_db;
CREATE DATABASE notification_db;
