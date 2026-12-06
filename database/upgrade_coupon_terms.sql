-- Run in the existing PAZAR schema. Existing coupons retain their original terms.
SET @ddl = IF(EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='coupons' AND column_name='min_goods'), 'SELECT 1', 'ALTER TABLE coupons ADD COLUMN min_goods DECIMAL(12,2) NOT NULL DEFAULT 0');
PREPARE upgrade FROM @ddl;
EXECUTE upgrade;
DEALLOCATE PREPARE upgrade;
