-- Select the existing PAZAR schema before running this upgrade.
SET NAMES utf8mb4;
SET @ddl = IF(EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='products' AND column_name='name_en'), 'SELECT 1', 'ALTER TABLE products ADD COLUMN name_en VARCHAR(100) DEFAULT NULL AFTER name');
PREPARE upgrade FROM @ddl;
EXECUTE upgrade;
DEALLOCATE PREPARE upgrade;
SET @ddl = IF(EXISTS (SELECT 1 FROM information_schema.columns WHERE table_schema=DATABASE() AND table_name='order_items' AND column_name='name_en'), 'SELECT 1', 'ALTER TABLE order_items ADD COLUMN name_en VARCHAR(100) DEFAULT NULL AFTER name');
PREPARE upgrade FROM @ddl;
EXECUTE upgrade;
DEALLOCATE PREPARE upgrade;
CREATE TEMPORARY TABLE pazar_seed_names (id INT PRIMARY KEY, tr VARCHAR(100), en VARCHAR(100)) CHARACTER SET utf8mb4;
INSERT INTO pazar_seed_names VALUES
(1,'Masa Lambası','Desk Lamp'),
(2,'Çalışma Masası','Desk'),
(3,'Kitaplık','Bookcase'),
(4,'Sandalye','Chair'),
(5,'Yastık','Pillow'),
(6,'Kilim','Rug'),
(7,'Çerçeve','Picture Frame'),
(8,'Perde','Curtain'),
(9,'Saksı','Flowerpot'),
(10,'Tabure','Stool'),
(11,'Ayna','Mirror'),
(12,'Sehpa','Coffee Table'),
(13,'Duvar Saati','Wall Clock'),
(14,'Örtü','Tablecloth'),
(15,'Raf','Shelf'),
(16,'Defter','Notebook'),
(17,'Kurşun Kalem','Pencil'),
(18,'Zımba','Stapler'),
(19,'Silgi','Eraser'),
(20,'Cetvel','Ruler'),
(21,'Dosya','File Folder'),
(22,'Not Kâğıdı','Notepaper'),
(23,'Kalemtıraş','Pencil Sharpener'),
(24,'Tahta Kalemi','Whiteboard Marker'),
(25,'Yapıştırıcı','Glue'),
(26,'Makas','Scissors'),
(27,'Klasör','Binder'),
(28,'Ataş','Paper Clip'),
(29,'Boya Seti','Paint Set'),
(30,'Ajanda','Planner'),
(31,'Kulaklık','Headphones'),
(32,'Şarj Kablosu','Charging Cable'),
(33,'Klavye','Keyboard'),
(34,'Fare','Mouse'),
(35,'Hoparlör','Speaker'),
(36,'Monitör','Monitor'),
(37,'USB Bellek','USB Flash Drive'),
(38,'Web Kamera','Webcam'),
(39,'Adaptör','Adapter'),
(40,'Mikrofon','Microphone'),
(41,'Kart Okuyucu','Card Reader'),
(42,'Yazıcı','Printer'),
(43,'Güç Kaynağı','Power Supply'),
(44,'Tablet','Tablet'),
(45,'Çoklayıcı','USB Hub');
UPDATE products p JOIN pazar_seed_names s ON s.id=p.product_id AND BINARY s.tr=BINARY p.name SET p.name_en=s.en WHERE p.name_en IS NULL;
UPDATE order_items p JOIN pazar_seed_names s ON s.id=p.product_id AND BINARY s.tr=BINARY p.name SET p.name_en=s.en WHERE p.name_en IS NULL;
DROP TEMPORARY TABLE pazar_seed_names;
