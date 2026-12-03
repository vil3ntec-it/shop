CREATE TABLE business_catalog (
  business_type text PRIMARY KEY,
  title text NOT NULL,
  stable text NOT NULL DEFAULT 'hidden' CHECK (stable IN ('public','private','hidden')),
  preview text NOT NULL DEFAULT 'hidden' CHECK (preview IN ('public','private','hidden')),
  private_user_id text REFERENCES users(id),
  revision integer NOT NULL DEFAULT 0,
  CHECK ((stable <> 'private' AND preview <> 'private') OR private_user_id IS NOT NULL)
);
INSERT INTO business_catalog (business_type,title,stable,preview) VALUES
('retail','فروشگاه معمولی','public','public'),
('wholesale','عمده‌فروشی','public','public'),
('mobile','موبایل‌فروشی','hidden','hidden'),
('auto_parts','قطعات موتر','public','public');
ALTER TABLE shops ADD CONSTRAINT shops_business_type_fk FOREIGN KEY (business_type) REFERENCES business_catalog(business_type) NOT VALID;
ALTER TABLE shops VALIDATE CONSTRAINT shops_business_type_fk;
ALTER TABLE shops DROP CONSTRAINT shops_business_type_check;
