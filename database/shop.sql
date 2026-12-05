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

UPDATE users SET store_name='Kampüs Kırtasiye' WHERE user_id=2 AND username='sell' AND store_name IS NULL;
UPDATE users SET store_name='Çarşı Market' WHERE user_id=4 AND username='sell2' AND store_name IS NULL;
