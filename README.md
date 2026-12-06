# Santa's Market

**CMPE343 – Object-Oriented Programming | Project 1 | Group 2**

Santa's Market is a command-line e-commerce application built with Java and a MySQL database․ Other features of the Santa's Market project include object-oriented programming techniques and the ability to shop in multiple languages and roles‚ English and Turkish․

## Features

- **Customers:** Browse and search products․ Sort search results․ Buy products in their cart by paying cash on delivery․ Take advantage of coupon offers․ Rate purchased products․
- **Sellers:** Make changes to product and store details‚ manage inventory‚ and view sales and other seller information․
- **Administrators:** Review and process seller applications and accept or reject sellers․ View reports on site usage․
- **General:**  Account setup‚ password security‚ database interactions‚ and console animations․

Sellers and administrators can use customer features․

## Getting Started

### 1. Prerequisites

- [Java JDK 25](https://adoptium.net/) (`java` and `javac` must be available in PATH)
- [MySQL Server 8.x](https://dev.mysql.com/downloads/mysql/)
- MySQL Connector/J 8.2.0 (included in `lib/`)

Clone or otherwise obtain access to the repository․ Open a terminal window in the project root directory and verify that a MySQL server is available on port 3306․

### 2. Database Setup

Connect to MySQL as `root` and execute the following SQL commands:

```sql
CREATE DATABASE cmpe343_shop CHARACTER SET utf8mb4 COLLATE utf8mb4_turkish_ci;
CREATE USER IF NOT EXISTS 'myuser'@'localhost' IDENTIFIED BY '1234';
GRANT ALL PRIVILEGES ON cmpe343_shop.* TO 'myuser'@'localhost';
USE cmpe343_shop;
```

Import `database/shop.sql`to create tables with sample data in the database․ The MySQL Workbench tool allows you to select the default database as `cmpe343_shop` and import the SQL file․

Alternatively‚ try copying and pasting one of these commands into Command Prompt at the project root on Windows or Terminal on macOS:

```bash
mysql -u root -p --default-character-set=utf8mb4 cmpe343_shop < database/shop.sql
```

The application connects to  `jdbc:mysql://localhost:3306/cmpe343_shop` using the default username  `myuser` and password `1234` by default. Default credentials are provided for local testing․

### 3. Build and Run

**Windows (PowerShell)**

```powershell
.\run.ps1
```

If PowerShell blocks script execution, use:

```powershell
powershell -ExecutionPolicy Bypass -File .\run.ps1
```

**macOS (Terminal)**

```bash
mkdir -p build
javac -encoding UTF-8 -d build $(find src -name "*.java")
java -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 -cp "build:lib/mysql-connector-j-8.2.0.jar" shop.app.Main
```

### 4. Demo Accounts

Select a language when you launch the app․ Log in with one of these accounts:

| Role | Username | Password |
| --- | --- | --- |
| Customer | `cust` | `cust` |
| Seller | `sell` | `sell` |
| Admin | `admin` | `admin` |
| Second Seller | `sell2` | `sell2` |

## Project Structure

```text
src/shop/       Java source code (models, services, and terminal UI)
database/       MySQL schema and demo data
lib/            JDBC driver
javadoc/        Generated API documentation
run.ps1         Windows build and run script
demo.mp4        Application demonstration
```

## Team Contributions

| Team Member | Responsibilities |
| --- | --- |
| Ömer Bakış |Authentication‚ password security‚ users and sessions‚ animations․|
| Caner Dilek | JDBC settings‚ multilingual terminal input‚ seller listings‚ product reviews․ |
| Selin Ağım | Product catalog‚ shopping cart‚ order processing‚ coupons․ |
| Tuna Hosaflıoğlu | Seller applications‚ records of purchases and sales‚ role-based menus․|
