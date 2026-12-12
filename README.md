# Core Banking System

A menu-driven core banking backend built using Core Java, JDBC, and MySQL. It supports customer onboarding, Savings and Current accounts, transactional fund transfers, rule-based fraud alerts, reporting, and CSV statement export.

## Tech Stack

- **Language:** Java (JDK 17, compatible with JDK 8+)
- **Database:** MySQL 8.x
- **Persistence:** JDBC (`mysql-connector-j`)
- **Build Tool:** Maven

## Features

- **Customer & Account Management:** Register customers with PAN/mobile validation and open Savings (4% interest, Rs. 1,000 minimum balance) or Current (Rs. 25,000 overdraft limit) accounts.
- **Transactions:** Deposit, withdraw, and transfer funds with JDBC transaction rollback on failures and row-level locking (`SELECT ... FOR UPDATE`) to prevent race conditions and deadlocks.
- **Fraud Alerts:** Flags debits that cross Rs. 50,000, exceed 3 outgoing transactions in 2 minutes, or drain 70%+ of an account balance. Open alerts are prioritized by severity (`HIGH`, `MEDIUM`, `LOW`).
- **Reports & Statements:** View per-account credit/debit totals, monthly spending breakdowns, top high-value transactions, and export account statements to CSV (`exports/`).
- **Admin Operations:** Freeze/unfreeze accounts, run annual interest payouts for active Savings accounts, and test concurrent bidirectional transfers.

## Project Structure

```text
core-banking-system/
├── pom.xml
├── sql/
│   ├── schema.sql
│   └── seed_data.sql
└── src/main/
    ├── resources/
    │   └── db.properties
    └── java/com/corebank/
        ├── Main.java
        ├── config/        # Database connection config
        ├── dao/           # JDBC data access layer
        ├── exception/     # Custom domain exceptions
        ├── model/         # Entities and DTOs
        ├── service/       # Banking, fraud, analytics, and load test services
        └── util/          # Formatting and CSV export utilities
```

## Setup

### 1. Create the Database
Run the schema and seed scripts in MySQL Workbench or the MySQL CLI:

```bash
mysql -u root -p < sql/schema.sql
mysql -u root -p < sql/seed_data.sql
```

### 2. Configure Database Credentials
Update `src/main/resources/db.properties` with your MySQL username and password:

```properties
db.url=jdbc:mysql://localhost:3306/core_banking_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Kolkata
db.username=root
db.password=your_password
```

### 3. Run the Application

**Using Maven:**
```bash
mvn clean compile
mvn exec:java
```

**Using STS / Eclipse / IntelliJ:**
Import as an **Existing Maven Project**, update `db.properties`, and run `com.corebank.Main`.
"# core-banking-system" 
