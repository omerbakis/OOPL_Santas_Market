SET NAMES utf8mb4;

CREATE TABLE users (
    store_name VARCHAR(60) DEFAULT NULL,
    user_id INT PRIMARY KEY AUTO_INCREMENT,
    username VARCHAR(40) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    name VARCHAR(60) NOT NULL, surname VARCHAR(60) NOT NULL, email VARCHAR(120) NOT NULL,
    role ENUM('Customer','Seller','Admin') NOT NULL DEFAULT 'Customer',
    seller_status ENUM('NONE','PENDING','APPROVED','REJECTED') NOT NULL DEFAULT 'NONE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
INSERT INTO users(username,password_hash,name,surname,email,role,seller_status) VALUES
    ('cust','600000:KQ3TQU6Xy9uFoD8wH+fKWg==:HvpaMOPK2fPAXeEh9aNxwE5yG8R6DyrORFfqh0hE1Ns=','Göktuğ','Ateş','cust@demo.test','Customer','NONE'),
    ('sell','600000:0VzgGMpaBvi3tbMq2TaDDw==:qrnOqrUYt9oq7JMnewAZUmt9VTF8iF2wBlFkreaJtXQ=','Derya','Şen','sell@demo.test','Seller','APPROVED'),
    ('admin','600000:NjXFzVudIywPABSKW29omQ==:L6oQTIt17S5E/Qb34VcrY1eqU+4WtoQb+p4WZsKvnMM=','Ece','İnce','admin@demo.test','Admin','NONE'),
    ('sell2','600000:DsO6s1bXr7k3EeeiViOA6g==:c7DE+oUJwwRx2XwrnsMWQeGcIKZzFHwx3QRJVwj4GrI=','Işıl','Öztürk','sell2@demo.test','Seller','APPROVED');

CREATE TABLE products (
    product_id INT PRIMARY KEY AUTO_INCREMENT, seller_id INT NOT NULL,
    name VARCHAR(100) NOT NULL, name_en VARCHAR(100) DEFAULT NULL,
    category ENUM('Home and Furniture','Stationery and Office','Electronics') NOT NULL,
    product_condition ENUM('new','second-hand') NOT NULL,
    price DECIMAL(12,2) NOT NULL CHECK(price>0), vat DECIMAL(5,2) NOT NULL CHECK(vat BETWEEN 0 AND 100),
    stock INT NOT NULL CHECK(stock>=0), active BOOLEAN NOT NULL DEFAULT TRUE,
    FOREIGN KEY(seller_id) REFERENCES users(user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
INSERT INTO products(seller_id,name,name_en,category,product_condition,price,vat,stock) VALUES
    (2,'Masa Lambası','Desk Lamp','Home and Furniture','new',200.00,20.00,10),
    (4,'Çalışma Masası','Desk','Home and Furniture','new',59.00,20.00,11),
    (2,'Kitaplık','Bookcase','Home and Furniture','second-hand',82.00,20.00,12),
    (4,'Sandalye','Chair','Home and Furniture','new',105.00,20.00,13),
    (2,'Yastık','Pillow','Home and Furniture','new',128.00,20.00,14),
    (4,'Kilim','Rug','Home and Furniture','second-hand',151.00,20.00,15),
    (2,'Çerçeve','Picture Frame','Home and Furniture','new',174.00,20.00,16),
    (4,'Perde','Curtain','Home and Furniture','new',197.00,20.00,17),
    (2,'Saksı','Flowerpot','Home and Furniture','second-hand',220.00,20.00,18),
    (4,'Tabure','Stool','Home and Furniture','new',243.00,20.00,19),
    (2,'Ayna','Mirror','Home and Furniture','new',266.00,20.00,20),
    (4,'Sehpa','Coffee Table','Home and Furniture','second-hand',289.00,20.00,21),
    (2,'Duvar Saati','Wall Clock','Home and Furniture','new',312.00,20.00,22),
    (4,'Örtü','Tablecloth','Home and Furniture','new',335.00,20.00,23),
    (2,'Raf','Shelf','Home and Furniture','second-hand',358.00,20.00,24),
    (2,'Defter','Notebook','Stationery and Office','new',200.00,20.00,10),
    (4,'Kurşun Kalem','Pencil','Stationery and Office','new',59.00,20.00,11),
    (2,'Zımba','Stapler','Stationery and Office','second-hand',82.00,20.00,12),
    (4,'Silgi','Eraser','Stationery and Office','new',105.00,20.00,13),
    (2,'Cetvel','Ruler','Stationery and Office','new',128.00,20.00,14),
    (4,'Dosya','File Folder','Stationery and Office','second-hand',151.00,20.00,15),
    (2,'Not Kâğıdı','Notepaper','Stationery and Office','new',174.00,20.00,16),
    (4,'Kalemtıraş','Pencil Sharpener','Stationery and Office','new',197.00,20.00,17),
    (2,'Tahta Kalemi','Whiteboard Marker','Stationery and Office','second-hand',220.00,20.00,18),
    (4,'Yapıştırıcı','Glue','Stationery and Office','new',243.00,20.00,19),
    (2,'Makas','Scissors','Stationery and Office','new',266.00,20.00,20),
    (4,'Klasör','Binder','Stationery and Office','second-hand',289.00,20.00,21),
    (2,'Ataş','Paper Clip','Stationery and Office','new',312.00,20.00,22),
    (4,'Boya Seti','Paint Set','Stationery and Office','new',335.00,20.00,23),
    (2,'Ajanda','Planner','Stationery and Office','second-hand',358.00,20.00,24),
    (2,'Kulaklık','Headphones','Electronics','new',200.00,20.00,10),
    (4,'Şarj Kablosu','Charging Cable','Electronics','new',59.00,20.00,11),
    (2,'Klavye','Keyboard','Electronics','second-hand',82.00,20.00,12),
    (4,'Fare','Mouse','Electronics','new',105.00,20.00,13),
    (2,'Hoparlör','Speaker','Electronics','new',128.00,20.00,14),
    (4,'Monitör','Monitor','Electronics','second-hand',151.00,20.00,15),
    (2,'USB Bellek','USB Flash Drive','Electronics','new',174.00,20.00,16),
    (4,'Web Kamera','Webcam','Electronics','new',197.00,20.00,17),
    (2,'Adaptör','Adapter','Electronics','second-hand',220.00,20.00,18),
    (4,'Mikrofon','Microphone','Electronics','new',243.00,20.00,19),
    (2,'Kart Okuyucu','Card Reader','Electronics','new',266.00,20.00,20),
    (4,'Yazıcı','Printer','Electronics','second-hand',289.00,20.00,21),
    (2,'Güç Kaynağı','Power Supply','Electronics','new',312.00,20.00,22),
    (4,'Tablet','Tablet','Electronics','new',335.00,20.00,23),
    (2,'Çoklayıcı','USB Hub','Electronics','second-hand',358.00,20.00,24);

CREATE TABLE cart_items (
    user_id INT NOT NULL, product_id INT NOT NULL, quantity INT NOT NULL CHECK(quantity>0),
    PRIMARY KEY(user_id,product_id), FOREIGN KEY(user_id) REFERENCES users(user_id),
    FOREIGN KEY(product_id) REFERENCES products(product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

ALTER TABLE users ADD COLUMN seller_revision INT NOT NULL DEFAULT 0;
CREATE TABLE seller_decisions (
    decision_id INT PRIMARY KEY AUTO_INCREMENT, admin_id INT NOT NULL, applicant_id INT NOT NULL,
    revision INT NOT NULL, undone BOOLEAN NOT NULL DEFAULT FALSE,
    FOREIGN KEY(admin_id) REFERENCES users(user_id), FOREIGN KEY(applicant_id) REFERENCES users(user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE profile_changes (
    user_id INT PRIMARY KEY, name VARCHAR(60) NOT NULL, surname VARCHAR(60) NOT NULL, email VARCHAR(120) NOT NULL,
    FOREIGN KEY(user_id) REFERENCES users(user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE orders (
    order_id INT PRIMARY KEY AUTO_INCREMENT, buyer_id INT NOT NULL, created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    payment ENUM('COD') NOT NULL DEFAULT 'COD', status ENUM('DELIVERED') NOT NULL DEFAULT 'DELIVERED',
    net DECIMAL(40,2) NOT NULL, tax DECIMAL(40,2) NOT NULL, shipping DECIMAL(12,2) NOT NULL,
    discount DECIMAL(40,2) NOT NULL, total DECIMAL(40,2) NOT NULL, FOREIGN KEY(buyer_id) REFERENCES users(user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE order_items (
    order_id INT NOT NULL, product_id INT NOT NULL, seller_id INT NOT NULL, name VARCHAR(100) NOT NULL, name_en VARCHAR(100) DEFAULT NULL,
    quantity INT NOT NULL, price DECIMAL(12,2) NOT NULL, vat DECIMAL(5,2) NOT NULL,
    PRIMARY KEY(order_id,product_id), FOREIGN KEY(order_id) REFERENCES orders(order_id),
    FOREIGN KEY(product_id) REFERENCES products(product_id), FOREIGN KEY(seller_id) REFERENCES users(user_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE ratings (
    user_id INT NOT NULL, product_id INT NOT NULL, score INT NOT NULL CHECK(score BETWEEN 1 AND 5),
    PRIMARY KEY(user_id,product_id), FOREIGN KEY(user_id) REFERENCES users(user_id), FOREIGN KEY(product_id) REFERENCES products(product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE coupons (
    coupon_id INT PRIMARY KEY AUTO_INCREMENT, user_id INT NOT NULL, source_order INT NOT NULL UNIQUE, used_order INT UNIQUE,
    kind ENUM('PERCENT','FIXED') NOT NULL, amount DECIMAL(8,2) NOT NULL, min_goods DECIMAL(12,2) NOT NULL DEFAULT 0,
    FOREIGN KEY(user_id) REFERENCES users(user_id), FOREIGN KEY(source_order) REFERENCES orders(order_id),
    FOREIGN KEY(used_order) REFERENCES orders(order_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

UPDATE users SET store_name='Kampüs Kırtasiye' WHERE user_id=2 AND username='sell' AND store_name IS NULL;
UPDATE users SET store_name='Çarşı Market' WHERE user_id=4 AND username='sell2' AND store_name IS NULL;
