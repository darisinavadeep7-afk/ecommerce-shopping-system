# ShopSphere — Java E-Commerce Shopping Management System

A desktop-based **E-Commerce Shopping Management System** built exclusively with **Core Java 17, Java Swing, JDBC, MySQL 8, and Maven**. Designed for clean layered architecture, ACID transactional checkout with anti-overselling row locks, BCrypt password security, and strict service-layer role-based access control.

## Technology Stack

| Layer | Technology |
| :--- | :--- |
| Programming Language | Core Java 17 |
| User Interface | Java Swing (`JFrame`, `JPanel`, `CardLayout`, `JTable`, `JDialog`, `SwingWorker`) |
| Database | MySQL 8 (`InnoDB`, `DECIMAL`, `CHECK` constraints, Foreign Keys) |
| Database Connectivity | JDBC + MySQL Connector/J 8.3.0 (`PreparedStatement`, manual transactions) |
| Security | BCrypt (`org.mindrot:jbcrypt:0.4`) + Service-layer RBAC |
| Build & Testing | Maven + JUnit 5 + Mockito |
| IDE Compatibility | IntelliJ IDEA & Eclipse |

## Key Features

### Customer Role
- Account registration with input validation, unique email enforcement, and BCrypt password hashing.
- Secure login with role detection.
- Browse active product catalogue with category filter and live keyword search.
- Product detail modal with stock availability and quantity selection.
- Persistent database-backed shopping cart (add, increase/decrease quantity, remove, `BigDecimal` subtotal & grand total).
- **Transactional Checkout**: Acquires pessimistic row locks (`SELECT ... FOR UPDATE`), re-validates stock, creates order & order items, deducts inventory, clears cart, and commits atomically (with full rollback on any failure).
- Order confirmation with `.txt` receipt export (`ReceiptExporter` via Java NIO) and order history tracking.

### Admin Role
- **Service-Layer Authorization**: Every method in `AdminService` enforces `AuthService.requireAdmin(actor)` and throws `UnauthorizedException` for non-admin callers.
- Admin dashboard statistics (total revenue, total orders, pending/confirmed orders, customer count, active products, low-stock alerts).
- Add new products, update existing products, activate/deactivate products, and update inventory stock quantities.
- View all customer orders and update order lifecycle status (`PENDING` -> `CONFIRMED` -> `SHIPPED` -> `DELIVERED` / `CANCELLED`).

## Local Setup Instructions

### 1. Prerequisites
- JDK 17 or later (`java -version`)
- Apache Maven 3.8+ (`mvn -version`)
- MySQL Server 8.0+

### 2. Create and Seed the MySQL Database
Run the provided schema script in MySQL Workbench or CLI:

```bash
mysql -u root -p < sql/schema.sql
```

This creates the `ecommerce_shop` database, all 7 normalized tables (`users`, `categories`, `products`, `cart`, `cart_items`, `orders`, `order_items`), constraints, indexes, 5 categories, and 16 realistic sample products.

### 3. Configure Database Credentials (No Hardcoded Passwords)
Choose **either** option:

- **Option A — Config File (Recommended for IDEs):**
  1. Copy `config.properties.example` to `config.properties` in the project root (`config.properties` is listed in `.gitignore`).
  2. Set your local `db.user` and `db.password`.
- **Option B — Environment Variables:**
  ```bash
  export ECOMMERCE_DB_URL="jdbc:mysql://localhost:3306/ecommerce_shop?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
  export ECOMMERCE_DB_USER="root"
  export ECOMMERCE_DB_PASSWORD="your_mysql_password"
  ```

### 4. Provision a Local Admin Account Safely
Admin credentials are never hardcoded in source code or SQL seed files. Create your local admin account via the built-in CLI bootstrapper:

```bash
mvn compile exec:java -Dexec.args="--create-admin"
```

### 5. Run the Desktop Application
- **Via Maven:**
  ```bash
  mvn exec:java
  ```
- **In IntelliJ IDEA:** File -> Open -> select `pom.xml` -> Open as Project -> Run `com.ecommerce.Main`.
- **In Eclipse:** File -> Import -> Maven -> Existing Maven Projects -> select project folder -> Run `com.ecommerce.Main` as Java Application.

### 6. Run Automated Tests (15 Functional Scenarios)
```bash
mvn test
```

## Project Documentation
- See `docs/INTERVIEW_PREP_AND_ARCHITECTURE.md` for Architecture, ER, and Class diagrams, all 15 functional test cases, resume bullets, and 30+ Ediko technical interview Q&As.
