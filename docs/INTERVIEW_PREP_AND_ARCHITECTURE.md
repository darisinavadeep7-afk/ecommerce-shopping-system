# ShopSphere E-Commerce System — Architecture, Diagrams, Test Cases & Ediko Interview Guide

## 1. Project Architecture Diagram

The application follows a strict 4-tier layered desktop architecture so UI components never execute SQL directly and business rules remain testable independently of Swing.

```mermaid
flowchart TB
    subgraph UI["Presentation Layer (com.ecommerce.ui - Java Swing)"]
        LF["LoginFrame & RegisterFrame"]
        CD["CustomerDashboard (ProductPanel, CartPanel, OrderPanel)"]
        AD["AdminDashboard (Stats, Add/Edit, Inventory, Orders)"]
    end

    subgraph SVC["Business Logic & Security Layer (com.ecommerce.service)"]
        AS["AuthService (BCrypt + RBAC Guards)"]
        PS["ProductService"]
        CS["CartService"]
        OS["OrderService (JDBC Transactions + FOR UPDATE)"]
        ADS["AdminService (requireAdmin on every method)"]
    end

    subgraph DAO["Data Access Layer (com.ecommerce.dao - JDBC PreparedStatement)"]
        UD["UserDAO"]
        CATD["CategoryDAO"]
        PD["ProductDAO"]
        CARTD["CartDAO"]
        OD["OrderDAO"]
    end

    subgraph UTIL["Utilities & Exceptions (com.ecommerce.util / exception)"]
        DBC["DBConnection (Env / config.properties)"]
        PW["PasswordUtil (BCrypt)"]
        VAL["ValidationUtil"]
        REC["ReceiptExporter (Java NIO)"]
    end

    DB[("MySQL 8 Database: ecommerce_shop")]

    LF --> AS
    CD --> PS
    CD --> CS
    CD --> OS
    CD --> REC
    AD --> ADS

    AS --> UD
    AS --> PW
    PS --> PD
    PS --> CATD
    CS --> CARTD
    CS --> PD
    OS --> CARTD
    OS --> PD
    OS --> OD
    ADS --> PD
    ADS --> CATD
    ADS --> OD
    ADS --> UD

    UD --> DBC
    CATD --> DBC
    PD --> DBC
    CARTD --> DBC
    OD --> DBC
    DBC --> DB
```

## 2. Database ER Diagram (`ecommerce_shop`)

```mermaid
erDiagram
    USERS ||--o| CART : "owns"
    USERS ||--o{ ORDERS : "places"
    CATEGORIES ||--o{ PRODUCTS : "contains"
    CART ||--o{ CART_ITEMS : "holds"
    PRODUCTS ||--o{ CART_ITEMS : "referenced_in"
    ORDERS ||--o{ ORDER_ITEMS : "contains"
    PRODUCTS ||--o{ ORDER_ITEMS : "purchased_as"

    USERS {
        int user_id PK
        varchar full_name
        varchar email UK
        varchar password_hash
        varchar phone
        varchar address
        enum role
        boolean is_active
        timestamp created_at
    }
    CATEGORIES {
        int category_id PK
        varchar name UK
        varchar description
        timestamp created_at
    }
    PRODUCTS {
        int product_id PK
        int category_id FK
        varchar name
        text description
        decimal price
        int stock_quantity
        varchar image_path
        boolean is_active
        timestamp created_at
        timestamp updated_at
    }
    CART {
        int cart_id PK
        int user_id FK
        timestamp created_at
        timestamp updated_at
    }
    CART_ITEMS {
        int cart_item_id PK
        int cart_id FK
        int product_id FK
        int quantity
        timestamp created_at
    }
    ORDERS {
        int order_id PK
        int user_id FK
        decimal total_amount
        enum status
        varchar shipping_address
        varchar payment_method
        timestamp created_at
        timestamp updated_at
    }
    ORDER_ITEMS {
        int order_item_id PK
        int order_id FK
        int product_id FK
        int quantity
        decimal unit_price
        decimal subtotal
        timestamp created_at
    }
```

## 3. Core Class Diagram

```mermaid
classDiagram
    class BaseEntity {
        <<abstract>>
        -int id
        -LocalDateTime createdAt
        +getId() int
        +getCreatedAt() LocalDateTime
    }
    class User {
        -String fullName
        -String email
        -String passwordHash
        -Role role
        -boolean active
        +isAdmin() boolean
    }
    class Category {
        -String name
        -String description
    }
    class Product {
        -int categoryId
        -String name
        -BigDecimal price
        -int stockQuantity
        -boolean active
        +isInStock() boolean
    }
    class Cart {
        -int userId
        -List~CartItem~ items
        +getGrandTotal() BigDecimal
        +getTotalItemCount() int
    }
    class CartItem {
        -int productId
        -BigDecimal unitPrice
        -int quantity
        +getSubtotal() BigDecimal
    }
    class Order {
        -int userId
        -BigDecimal totalAmount
        -OrderStatus status
        -List~OrderItem~ items
    }
    class OrderItem {
        -int productId
        -int quantity
        -BigDecimal unitPrice
        -BigDecimal subtotal
    }
    class GenericDAO~T~ {
        <<interface>>
        +findById(int id) Optional~T~
        +findAll() List~T~
    }

    BaseEntity <|-- User
    BaseEntity <|-- Category
    BaseEntity <|-- Product
    BaseEntity <|-- Cart
    BaseEntity <|-- CartItem
    BaseEntity <|-- Order
    BaseEntity <|-- OrderItem
    Cart "1" *-- "*" CartItem
    Order "1" *-- "*" OrderItem
```

## 4. Functional Test Cases (15 Required Scenarios)

All 15 scenarios are automated in `src/test/java/com/ecommerce/EcommerceSystemTest.java` using JUnit 5 and Mockito.

| ID | Scenario | Input / Action | Expected Result | Automated Test |
| :--- | :--- | :--- | :--- | :--- |
| TC-01 | Customer registration | Valid name, unique email, 8+ char alphanumeric password | Account saved with `CUSTOMER` role; password stored as BCrypt hash | `testCustomerRegistration` |
| TC-02 | Customer login | Registered email + matching password | Authenticated `User` returned; opens `CustomerDashboard` | `testCustomerLoginSuccess` |
| TC-03 | Invalid login | Registered email + wrong password | Throws `AuthenticationException` ("Invalid email or password.") | `testInvalidLogin` |
| TC-04 | Duplicate registration | Already-registered email | Throws `ValidationException` preventing duplicate account | `testDuplicateRegistration` |
| TC-05 | Product search | Keyword `"Keychron"` + Electronics category | Returns matching active product(s) only | `testProductSearch` |
| TC-06 | Add to cart | Product with stock 10, add qty 2 | `cart_items` upserted with qty 2 | `testAddToCart` |
| TC-07 | Update cart quantity | Update qty from 2 to 4 (stock 10) | `cart_items` updated to qty 4; totals recalculated with `BigDecimal` | `testUpdateCartQuantity` |
| TC-08 | Remove cart item | Remove product ID 101 from cart | Item deleted from `cart_items`; cart total updated | `testRemoveCartItem` |
| TC-09 | Successful checkout | Cart with 2 items, valid address & payment | `setAutoCommit(false)`, row lock `FOR UPDATE`, order + items created, stock deducted, cart cleared, `commit()` called | `testSuccessfulCheckout` |
| TC-10 | Insufficient stock | Request qty 25 when stock is 10 | Throws `InsufficientStockException`; cart/stock unchanged | `testInsufficientStock` |
| TC-11 | Failed checkout & rollback | `SQLException` thrown during `createOrder` | `conn.rollback()` invoked; `conn.commit()` never called; zero partial writes | `testFailedCheckoutTriggersRollback` |
| TC-12 | Order history | Customer requests past orders | Returns customer's orders sorted newest first with statuses | `testOrderHistory` |
| TC-13 | Admin product creation | Admin adds new product with valid price/stock | Product persisted with generated ID and `ACTIVE` status | `testAdminProductCreation` |
| TC-14 | Admin stock update | Admin sets stock to 50 for product 101 | `products.stock_quantity` updated to 50 | `testAdminStockUpdate` |
| TC-15 | Unauthorized admin op | `CUSTOMER` invokes `adminService.updateStock` | Throws `UnauthorizedException`; DAO never called | `testUnauthorizedAdminOperation` |

## 5. Resume-Ready Project Description

**E-Commerce Shopping Management System (Core Java 17, Swing, JDBC, MySQL 8, Maven)**
- Engineered a 4-tier desktop e-commerce platform (Model, DAO, Service, Swing UI) supporting Customer and Admin roles across 16 interactive screens without external backend frameworks.
- Implemented ACID-compliant transactional checkout in JDBC (`setAutoCommit(false)`, `commit()`, `rollback()`) paired with MySQL `SELECT ... FOR UPDATE` pessimistic row locking to eliminate overselling during concurrent checkouts.
- Built secure authentication and authorization using BCrypt password hashing, parameterized `PreparedStatement` queries against SQL injection, `BigDecimal` monetary arithmetic, and service-layer role enforcement (`AuthService.requireAdmin`).
- Automated 15 functional test scenarios using JUnit 5 and Mockito covering authentication, stock validation, transaction rollback, and role-based access control.

## 6. Architecture & Core Concept Explanations (For Interview Walkthrough)

### Why JDBC Instead of Hibernate/Spring?
Using pure JDBC demonstrates mastery of what ORM frameworks abstract away: connection lifecycle management, `PreparedStatement` parameter binding, `ResultSet` mapping, manual transaction boundaries (`setAutoCommit(false)` / `commit()` / `rollback()`), and SQL row-level locking (`FOR UPDATE`).

### How JDBC Connects Java to MySQL
`DBConnection.getConnection()` loads `com.mysql.cj.jdbc.Driver` and reads `ECOMMERCE_DB_URL`, `ECOMMERCE_DB_USER`, and `ECOMMERCE_DB_PASSWORD` from environment variables (or a gitignored `config.properties` file). `DriverManager.getConnection(...)` opens a TCP session to MySQL 8 on port 3306. Every DAO uses `try-with-resources` so `Connection`, `PreparedStatement`, and `ResultSet` are closed deterministically.

### How PreparedStatement Prevents SQL Injection
SQL structure is sent to MySQL with `?` placeholders and compiled into an execution plan first. User-supplied values (`ps.setString(1, email)`) are transmitted separately as typed parameters—never concatenated into SQL text—so input like `' OR '1'='1` is treated purely as a literal string.

### How Transactions, Rollback, and Concurrent Stock Locking Work
In `OrderService.checkout(...)`:
1. `conn.setAutoCommit(false)` begins a single database transaction.
2. For each cart item, `ProductDAO.findByIdForUpdate(conn, productId)` runs `SELECT ... FOR UPDATE`, placing an InnoDB exclusive row lock on that product row. Any concurrent customer checking out the same product blocks until this transaction commits or rolls back.
3. Stock is re-validated against the locked row.
4. `orders`, `order_items`, `UPDATE products SET stock_quantity = stock_quantity - ? WHERE product_id = ? AND stock_quantity >= ?`, and `DELETE FROM cart_items` all run on the **same `Connection`**.
5. Only if every step succeeds does `conn.commit()` persist the changes. If any `EcommerceException` or `SQLException` occurs, `conn.rollback()` undoes every write atomically.

### How OOP Concepts Are Applied Naturally
- **Encapsulation**: All fields in `model/*` are `private` with controlled getters/setters and helper methods (`Product.isInStock()`, `Cart.getGrandTotal()`).
- **Abstraction & Inheritance**: `BaseEntity` is an `abstract` superclass encapsulating `id` and `createdAt` inherited by all 7 domain models.
- **Interfaces & Polymorphism**: `GenericDAO<T>` defines a shared persistence contract implemented by `UserDAO`, `CategoryDAO`, `ProductDAO`, and `OrderDAO`.
- **Method Overloading**: `ProductService.searchProducts(String)` and `searchProducts(String, Integer)`, plus `ValidationUtil.requireNonBlank(String, String)` and `requireNonBlank(String, String, int)`.
- **Method Overriding**: `toString()` in models, `isCellEditable()` in Swing `DefaultTableModel`, and `doInBackground()`/`done()` in `SwingWorker`.
- **Collections**: `ArrayList` for product/order/cart lists and `HashMap<Integer, Order>` / `HashMap<Integer, Product>` in UI panels for O(1) lookup by selected table ID.
- **Multithreading Basics**: `SwingWorker` runs database queries off the Swing Event Dispatch Thread (EDT) so the UI never freezes.

### Challenges Encountered & Solutions
1. **Preventing Overselling Under Concurrency**: Checking stock before checkout isn't enough because two users can pass the check simultaneously. Solved with `SELECT ... FOR UPDATE` row locks inside a manual JDBC transaction plus a conditional `WHERE stock_quantity >= ?` guard.
2. **Floating-Point Precision Errors in Totals**: `double` introduces binary rounding artifacts (e.g., `0.1 + 0.2 = 0.30000000000000004`). Solved by using `BigDecimal` in Java and `DECIMAL(10,2)` / `DECIMAL(12,2)` in MySQL.
3. **Avoid Hardcoded Admin Credentials**: Solved by providing a safe CLI bootstrapper (`mvn exec:java -Dexec.args="--create-admin"`) that reads passwords via `System.console().readPassword()` and hashes them with BCrypt.

## 7. 32 Technical Interview Questions & Answers (Ediko Prep)

1. **Q: Walk me through the architecture of your E-Commerce application.**
   **A:** It uses a 4-layer architecture: `ui` (Java Swing screens), `service` (business logic, validation, RBAC, transaction management), `dao` (JDBC + `PreparedStatement` SQL queries), and `model` (domain entities extending `BaseEntity`). Each layer only talks to the layer directly below it, keeping SQL completely out of Swing event handlers.

2. **Q: Why did you choose JDBC instead of Hibernate or Spring Data JPA?**
   **A:** Core JDBC gives full visibility and control over SQL queries, connection lifecycles, transaction boundaries, and row-level locks (`FOR UPDATE`). It proves I understand how relational persistence works under the hood before relying on framework magic.

3. **Q: Why do you use `BigDecimal` instead of `double` or `float` for prices and totals?**
   **A:** `double` and `float` use binary floating-point representation (IEEE 754), which cannot represent many base-10 fractions accurately and causes rounding errors in invoices. `BigDecimal` provides exact decimal arithmetic and maps cleanly to MySQL `DECIMAL(10,2)`.

4. **Q: How does `PreparedStatement` prevent SQL injection?**
   **A:** `PreparedStatement` pre-compiles the SQL template with `?` placeholders on the database server and binds user inputs separately as typed parameters. Because input is never concatenated into the SQL string, special characters like quotes or `--` cannot alter query structure.

5. **Q: Explain how your checkout transaction works step by step.**
   **A:** `OrderService.checkout()` opens one JDBC `Connection`, calls `conn.setAutoCommit(false)`, fetches the cart, locks each product row with `SELECT ... FOR UPDATE`, re-validates active status and stock, inserts into `orders` and `order_items`, deducts stock, clears `cart_items`, and calls `conn.commit()`. Any exception triggers `conn.rollback()` in the `catch` block and restores `autoCommit(true)` before closing in `finally`.

6. **Q: What happens if two customers try to buy the last 1 unit of a product at the exact same millisecond?**
   **A:** Both call `ProductDAO.findByIdForUpdate(conn, productId)` which runs `SELECT ... FOR UPDATE` on InnoDB. Transaction A acquires the exclusive row lock first; Transaction B blocks until Transaction A commits and reduces stock to 0. When Transaction B unblocks, it reads `stock_quantity = 0`, fails validation, throws `InsufficientStockException`, and rolls back cleanly.

7. **Q: Why do you pass the `Connection` object into DAO methods during checkout instead of letting each DAO open its own connection?**
   **A:** A database transaction in JDBC is scoped to a single `Connection`. If `OrderDAO.createOrder` and `ProductDAO.deductStock` opened separate connections, they would run in separate transactions and a rollback on one would not undo the other.

8. **Q: How do you handle passwords securely in your application?**
   **A:** `PasswordUtil` hashes passwords using BCrypt (`BCrypt.hashpw(plain, BCrypt.gensalt(12))`) with a per-user random salt and cost factor 12. Only the hash is stored in `users.password_hash`. During login, `BCrypt.checkpw()` verifies the candidate password in constant time.

9. **Q: Why is BCrypt better than SHA-256 for password hashing?**
   **A:** SHA-256 is designed to be fast, making it vulnerable to GPU brute-force attacks, and does not include a built-in salt. BCrypt is intentionally slow (adaptive work factor) and embeds a unique random salt in every hash, defending against both rainbow tables and brute-force attacks.

10. **Q: How do you enforce Role-Based Access Control (RBAC)?**
    **A:** Not just in the UI. While customers only see `CustomerDashboard`, every method in `AdminService` explicitly calls `AuthService.requireAdmin(actor)` first, throwing `UnauthorizedException` if the user is null, inactive, or not `Role.ADMIN`. This is verified by `TC-15` in `EcommerceSystemTest`.

11. **Q: Why did you create custom exception classes instead of throwing `Exception` or `RuntimeException`?**
    **A:** Custom exceptions (`AuthenticationException`, `UnauthorizedException`, `InsufficientStockException`, `ValidationException`, `ResourceNotFoundException`) all extend `EcommerceException`. They let the UI display precise, user-friendly messages and let `InsufficientStockException` carry structured context (`productId`, `requestedQuantity`, `availableStock`).

12. **Q: Explain `try-with-resources` and why you use it in every DAO.**
    **A:** `Connection`, `PreparedStatement`, and `ResultSet` implement `AutoCloseable`. Wrapping them in `try-with-resources` guarantees they are closed automatically in reverse order even if an exception occurs, preventing database connection leaks.

13. **Q: Why didn't you use `try-with-resources` directly on `Connection` in `OrderService.checkout()`?**
    **A:** Because I need the `Connection` to remain open inside the `catch` block so I can call `conn.rollback()` before closing it. Closing it inside `finally` after handling rollback ensures rollback always executes on an active connection.

14. **Q: How does `BaseEntity` demonstrate Abstraction and Inheritance?**
    **A:** `BaseEntity` is an `abstract` class holding shared fields (`id`, `createdAt`) and accessors. All 7 model classes extend it, eliminating boilerplate while preventing direct instantiation of a generic entity.

15. **Q: Where do you use Interfaces and Polymorphism in this project?**
    **A:** `GenericDAO<T>` defines `findById(int)` and `findAll()`. `UserDAO`, `CategoryDAO`, `ProductDAO`, and `OrderDAO` implement it with entity-specific SQL and `ResultSet` mapping. Also, `OrderService.ConnectionSupplier` is a `@FunctionalInterface` allowing production code to pass `DBConnection::getConnection` and tests to inject a mocked `Connection`.

16. **Q: Give an example of Method Overloading and Method Overriding in your code.**
    **A:** Overloading: `ProductService.searchProducts(String keyword)` and `searchProducts(String keyword, Integer categoryId)`, plus `ValidationUtil.requireNonBlank` (2-arg and 3-arg). Overriding: `toString()` in `User`/`Product`/`Category`, `isCellEditable()` in `DefaultTableModel`, and `doInBackground()`/`done()` in `SwingWorker`.

17. **Q: Why did you use `HashMap` in `OrderPanel` and `AdminDashboard`?**
    **A:** After loading orders or products into a `JTable`, storing them in a `Map<Integer, Order>` or `Map<Integer, Product>` keyed by ID allows O(1) lookup when the user selects a row and clicks "View Details" or "Update Product", avoiding an extra database round-trip or O(n) list scan.

18. **Q: Why did you use `SwingWorker` in `CustomerDashboard` and `ProductPanel`?**
    **A:** Java Swing is single-threaded on the Event Dispatch Thread (EDT). Running JDBC queries directly on the EDT freezes the UI. `SwingWorker` executes the database call in a background worker thread (`doInBackground()`) and safely updates Swing components back on the EDT (`done()`).

19. **Q: How does `CardLayout` improve your Swing UI design?**
    **A:** `CardLayout` lets `LoginFrame`, `CustomerDashboard`, and `AdminDashboard` swap between multiple views (Welcome/Login, Catalogue/Cart/Orders, Overview/Inventory/Add Product/Orders) inside the same `JFrame` without spawning cluttered popup windows.

20. **Q: How did you prevent negative prices or negative stock at the database level?**
    **A:** In `sql/schema.sql`, `products` enforces `CHECK (price >= 0.00)` and `CHECK (stock_quantity >= 0)`. Even if a bug bypassed Java `ValidationUtil`, MySQL 8 rejects invalid writes.

21. **Q: Explain the difference between `ON DELETE CASCADE` and `ON DELETE RESTRICT` in your schema.**
    **A:** `cart_items` uses `ON DELETE CASCADE` on `cart_id` because removing a cart should remove its line items. `orders` uses `ON DELETE RESTRICT` on `user_id` and `order_items` uses `ON DELETE RESTRICT` on `product_id` so historical financial records can never be accidentally destroyed—that's why admins deactivate products (`is_active = FALSE`) instead of hard-deleting them.

22. **Q: Why do you store `unit_price` inside `order_items` when `products` already has `price`?**
    **A:** Product prices change over time. Storing `unit_price` and `subtotal` in `order_items` captures an immutable historical snapshot of what the customer actually paid at checkout time.

23. **Q: How does `ON DUPLICATE KEY UPDATE` work in `CartDAO.upsertCartItem`?**
    **A:** `cart_items` has a `UNIQUE (cart_id, product_id)` constraint. When a customer adds an item already in their cart, `INSERT ... ON DUPLICATE KEY UPDATE quantity = VALUES(quantity)` updates the existing row in a single atomic SQL statement instead of requiring separate insert/update branches.

24. **Q: How did you avoid hardcoding database and admin passwords?**
    **A:** `DBConnection` reads `ECOMMERCE_DB_USER` and `ECOMMERCE_DB_PASSWORD` from environment variables with fallback to a gitignored `config.properties` file. Admin accounts are provisioned locally using `Main --create-admin`, which prompts interactively and hashes the password with BCrypt.

25. **Q: How do you test JDBC rollback without requiring a live MySQL server during unit tests?**
    **A:** `OrderService` accepts a `ConnectionSupplier` via constructor injection. In `EcommerceSystemTest`, Mockito injects a mock `Connection`, triggers a `SQLException` inside `orderDAO.createOrder`, and verifies `mockConnection.rollback()` was called while `mockConnection.commit()` was never called.

26. **Q: What is the difference between `Statement.RETURN_GENERATED_KEYS` and querying `MAX(id)`?**
    **A:** `RETURN_GENERATED_KEYS` safely retrieves the exact `AUTO_INCREMENT` ID generated by *your* session's `INSERT`. Querying `MAX(id)` is a race condition bug because another concurrent user's insert could return their ID instead of yours.

27. **Q: How does `Optional<T>` improve null safety in your DAO layer?**
    **A:** Methods like `UserDAO.findByEmail()` and `ProductDAO.findById()` return `Optional<T>` instead of `null`. Callers must explicitly handle absence (e.g., `.orElseThrow(() -> new ResourceNotFoundException(...))`), eliminating silent `NullPointerException`s.

28. **Q: Why did you add indexes like `idx_products_category`, `idx_products_name`, and `idx_orders_user`?**
    **A:** Filtering products by category, searching by name, and loading a customer's order history are the most frequent read paths. Indexes allow MySQL InnoDB to avoid full table scans as data grows.

29. **Q: How does `ReceiptExporter` demonstrate Java File Handling and the Date/Time API?**
    **A:** It uses `java.nio.file.Files.createDirectories` and `Files.writeString` (UTF-8) to generate formatted `.txt` order receipts in a `receipts/` folder, formatting `LocalDateTime` timestamps with `DateTimeFormatter`.

30. **Q: What would you change if you had to scale this system from a desktop app to 10,000 concurrent web users?**
    **A:** I would introduce a HikariCP connection pool in `DBConnection`, expose the existing `service` layer behind a REST API, add optimistic locking (`version` column) or distributed inventory reservation for high-contention SKUs, and add Redis caching for read-heavy product catalogues.

31. **Q: Why did you use `ENUM` for `users.role` and `orders.status` in MySQL and Java?**
    **A:** Enums restrict values to a fixed, type-safe domain (`CUSTOMER`/`ADMIN`, `PENDING`/`CONFIRMED`/`SHIPPED`/`DELIVERED`/`CANCELLED`), preventing invalid strings both at compile time in Java and at storage time in MySQL.

32. **Q: How do you ensure `CartService` cannot add more items than available stock when the item is already in the cart?**
    **A:** `CartService.addToCart()` fetches any existing `CartItem`, computes `targetQuantity = existingQty + quantityToAdd`, and validates `targetQuantity <= product.getStockQuantity()` before calling `upsertCartItem`. If exceeded, it throws `InsufficientStockException`.
