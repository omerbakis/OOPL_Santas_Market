SET NAMES utf8mb4;
SET @ddl = IF(EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='users' AND column_name='store_name'), 'SELECT 1', 'ALTER TABLE users ADD COLUMN store_name VARCHAR(60) DEFAULT NULL');
PREPARE upgrade FROM @ddl;
EXECUTE upgrade;
DEALLOCATE PREPARE upgrade;
UPDATE users SET store_name='Kampüs Kırtasiye' WHERE user_id=2 AND username='sell' AND store_name IS NULL;
UPDATE users SET store_name='Çarşı Market' WHERE user_id=4 AND username='sell2' AND store_name IS NULL;
