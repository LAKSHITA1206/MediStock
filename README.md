# MediStock – Medical Store Inventory Management System

A complete Core Java, Java Swing, JDBC, and MySQL desktop application built for small clinics and medical stores to manage medicine inventory, monitor expiry dates, track stock movements, maintain supplier records, and export CSV reports.

---

## Features

- **Modern Animated Swing UI**:
  - Soft medical white, blue, and teal design system (`Theme.java`)
  - Gradient sidebar navigation with a smooth **sliding active indicator**
  - Horizontal **slide + alpha cross-fade transitions** between views
  - **Animated KPI stat counters** and live stock-health progress bar on the Dashboard
  - **Animated sliding toast notifications** for create/update/export feedback
- **Dashboard**: Real-time total medicines, total stock units, low-stock count, expired items, near-expiry count, recent stock transactions, and live alerts feed.
- **Medicine Inventory**: Search by partial name, ID, or batch number; filter by category; view details; update medicine metadata; delete medicines; red/orange status highlighting.
- **Add Medicine**: Validated form with quick expiry date presets (`+6M`, `+1Y`, `+2Y`), supplier selection, and automatic initial `PURCHASE` transaction logging.
- **Suppliers**: Full CRUD with search and referential-integrity protection (prevents deleting suppliers still linked to medicines).
- **Stock Transactions**: Record `PURCHASE`, `SALE`, and `ADJUSTMENT` movements atomically using JDBC transactions (`setAutoCommit(false)`). Prevents negative stock and logs every stock change.
- **Expiry Monitoring**: Dedicated tabs for Expired, <= 30 days, <= 60 days, and <= 90 days with red/orange highlighting.
- **Reports & CSV Export**: Generate Complete Inventory, Low-Stock, Expiry, and Stock Transaction reports and export any report to UTF-8 CSV.

---

## Project Structure

```text
f:\oop aat\
├── database/
│   └── medistock.sql          # MySQL database schema + sample data
├── .mvn/wrapper/              # Maven Wrapper configuration
├── mvnw.cmd                   # Downloads and runs Maven when it is not installed
├── pom.xml                    # Maven build and MySQL Connector/J dependency
├── src/
│   ├── Main.java              # Application entry point
│   ├── database/
│   │   └── DBConnection.java  # JDBC connection & db.properties manager
│   ├── model/
│   │   ├── Product.java       # Abstract base class
│   │   ├── Medicine.java      # Extends Product
│   │   ├── Supplier.java      # Supplier model & JDBC operations
│   │   └── StockTransaction.java
│   ├── manager/
│   │   ├── InventoryManager.java
│   │   └── AlertManager.java
│   ├── gui/
│   │   ├── Theme.java
│   │   ├── MainFrame.java
│   │   ├── DashboardPanel.java
│   │   ├── MedicinePanel.java
│   │   ├── AddMedicinePanel.java
│   │   ├── SupplierPanel.java
│   │   ├── TransactionPanel.java
│   │   ├── ExpiryPanel.java
│   │   └── ReportsPanel.java
│   └── utils/
│       ├── MediStockException.java
│       ├── ValidationUtils.java
│       └── CSVExporter.java
├── db.properties              # MySQL host, port, db, username, password
└── README.md
```

---

## Setup Instructions

### 1. Connect to the Existing Database
Ensure **MySQL Server 8.x** is running on `localhost:3306` and the existing `medistock` database contains the `Suppliers`, `Medicines`, and `StockTransactions` tables. Do not rerun `database/medistock.sql` on an existing database: it drops and recreates those tables.

### 2. Configure MySQL Credentials
Edit `db.properties` in the project root and use the username and password configured for your local MySQL Server. MediStock reads and writes this file relative to the JVM's working directory, so run the app with the project root as its working directory. The password is stored as plain text in this local file; keep it private and do not commit or share it:
```properties
db.host=localhost
db.port=3306
db.name=medistock
db.user=root
db.password=YOUR_LOCAL_MYSQL_PASSWORD
```
Replace `root` if your MySQL username is different, and replace the password value with your local password (leave it empty only if your MySQL account has no password). Do not send or commit your password. Alternatively, click **"MySQL Offline (Configure)"** or **"MySQL Connected"** in the top-right header bar to enter and test the credentials inside MediStock.

### 3. Build and Run
Run these commands from the project root in PowerShell. The Maven Wrapper downloads Maven when needed, and Maven resolves MySQL Connector/J from Maven Central; no manual JAR download is required.

```powershell
.\mvnw.cmd clean compile
.\mvnw.cmd exec:java
```

VS Code's **Extension Pack for Java** can also import the project from `pom.xml` and resolve the Maven dependency.
