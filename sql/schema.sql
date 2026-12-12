CREATE DATABASE IF NOT EXISTS core_banking_db;
USE core_banking_db;

DROP VIEW IF EXISTS v_monthly_transaction_stats;
DROP VIEW IF EXISTS v_account_summary;
DROP TABLE IF EXISTS fraud_alerts;
DROP TABLE IF EXISTS transactions;
DROP TABLE IF EXISTS accounts;
DROP TABLE IF EXISTS customers;

CREATE TABLE customers (
    customer_id INT AUTO_INCREMENT PRIMARY KEY,
    full_name   VARCHAR(100) NOT NULL,
    email       VARCHAR(120) NOT NULL UNIQUE,
    phone       VARCHAR(15)  NOT NULL UNIQUE,
    pan_number  VARCHAR(10)  NOT NULL UNIQUE,
    created_at  TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE accounts (
    account_number  VARCHAR(20)    PRIMARY KEY,
    customer_id     INT            NOT NULL,
    account_type    ENUM('SAVINGS', 'CURRENT') NOT NULL,
    balance         DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    status          ENUM('ACTIVE', 'FROZEN', 'CLOSED') NOT NULL DEFAULT 'ACTIVE',
    overdraft_limit DECIMAL(15, 2) NOT NULL DEFAULT 0.00,
    interest_rate   DECIMAL(5, 2)  NOT NULL DEFAULT 0.00,
    created_at      TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_accounts_customer
        FOREIGN KEY (customer_id) REFERENCES customers(customer_id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT chk_balance_overdraft
        CHECK (balance >= -overdraft_limit)
);

CREATE INDEX idx_accounts_customer ON accounts(customer_id);
CREATE INDEX idx_accounts_status   ON accounts(status);

CREATE TABLE transactions (
    transaction_id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    reference_no         VARCHAR(36)    NOT NULL,
    account_number       VARCHAR(20)    NOT NULL,
    counterparty_account VARCHAR(20)    NULL,
    transaction_type     ENUM('DEPOSIT', 'WITHDRAWAL', 'TRANSFER_IN', 'TRANSFER_OUT', 'INTEREST_CREDIT') NOT NULL,
    amount               DECIMAL(15, 2) NOT NULL,
    balance_after        DECIMAL(15, 2) NOT NULL,
    description          VARCHAR(255)   NULL,
    created_at           TIMESTAMP      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_transactions_account
        FOREIGN KEY (account_number) REFERENCES accounts(account_number)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT chk_tx_amount_positive
        CHECK (amount > 0)
);

CREATE INDEX idx_tx_account_date ON transactions(account_number, created_at);
CREATE INDEX idx_tx_reference    ON transactions(reference_no);

CREATE TABLE fraud_alerts (
    alert_id       BIGINT AUTO_INCREMENT PRIMARY KEY,
    transaction_id BIGINT       NOT NULL,
    account_number VARCHAR(20)  NOT NULL,
    rule_name      VARCHAR(80)  NOT NULL,
    severity       ENUM('LOW', 'MEDIUM', 'HIGH') NOT NULL,
    reason         VARCHAR(255) NOT NULL,
    status         ENUM('OPEN', 'RESOLVED') NOT NULL DEFAULT 'OPEN',
    created_at     TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_fraud_transaction
        FOREIGN KEY (transaction_id) REFERENCES transactions(transaction_id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    CONSTRAINT fk_fraud_account
        FOREIGN KEY (account_number) REFERENCES accounts(account_number)
        ON DELETE RESTRICT ON UPDATE CASCADE
);

CREATE INDEX idx_fraud_status_severity ON fraud_alerts(status, severity);
CREATE INDEX idx_fraud_account         ON fraud_alerts(account_number);

CREATE VIEW v_account_summary AS
SELECT
    a.account_number,
    c.customer_id,
    c.full_name AS customer_name,
    c.email,
    a.account_type,
    a.balance,
    a.status,
    a.interest_rate,
    a.overdraft_limit,
    COUNT(t.transaction_id) AS total_transactions,
    COALESCE(SUM(t.amount), 0.00) AS total_volume
FROM accounts a
INNER JOIN customers c ON a.customer_id = c.customer_id
LEFT JOIN transactions t ON a.account_number = t.account_number
GROUP BY
    a.account_number, c.customer_id, c.full_name, c.email,
    a.account_type, a.balance, a.status, a.interest_rate, a.overdraft_limit;

CREATE VIEW v_monthly_transaction_stats AS
SELECT
    account_number,
    DATE_FORMAT(created_at, '%Y-%m') AS tx_month,
    COUNT(*) AS tx_count,
    SUM(CASE WHEN transaction_type IN ('DEPOSIT', 'TRANSFER_IN', 'INTEREST_CREDIT') THEN amount ELSE 0 END) AS total_credits,
    SUM(CASE WHEN transaction_type IN ('WITHDRAWAL', 'TRANSFER_OUT') THEN amount ELSE 0 END) AS total_debits
FROM transactions
GROUP BY account_number, DATE_FORMAT(created_at, '%Y-%m');
