ALTER TABLE shops ADD CONSTRAINT shops_business_type_check CHECK (business_type IN ('retail','wholesale','mobile','auto_parts'));
ALTER TABLE shops DROP CONSTRAINT shops_business_type_fk;
DROP TABLE business_catalog;
DELETE FROM schema_migrations WHERE version = '973_business_catalog.sql';
