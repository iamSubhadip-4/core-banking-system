USE core_banking_db;

INSERT INTO customers (full_name, email, phone, pan_number) VALUES
('Aarav Chatterjee', 'aarav.chatterjee@example.com', '9830011223', 'ABCDE1234F'),
('Priya Mukherjee',  'priya.mukherjee@example.com',  '9830044556', 'BCDEF2345G'),
('Rohan Deshmukh',   'rohan.deshmukh@example.com',   '9820077889', 'CDEFG3456H'),
('Ananya Iyer',      'ananya.iyer@example.com',      '9840099001', 'DEFGH4567J');

INSERT INTO accounts (account_number, customer_id, account_type, balance, status, overdraft_limit, interest_rate) VALUES
('CB2026000001', 1, 'SAVINGS', 85000.00,  'ACTIVE', 0.00,     4.00),
('CB2026000002', 2, 'SAVINGS', 142500.00, 'ACTIVE', 0.00,     4.00),
('CB2026000003', 3, 'CURRENT', 210000.00, 'ACTIVE', 25000.00, 0.00),
('CB2026000004', 4, 'SAVINGS', 32000.00,  'ACTIVE', 0.00,     4.00);

INSERT INTO transactions (reference_no, account_number, counterparty_account, transaction_type, amount, balance_after, description, created_at) VALUES
('REF-SEED-0001', 'CB2026000001', NULL,           'DEPOSIT',      100000.00, 100000.00, 'Opening Deposit',          NOW() - INTERVAL 25 DAY),
('REF-SEED-0002', 'CB2026000001', 'CB2026000002', 'TRANSFER_OUT',  15000.00,  85000.00, 'Rent payment',             NOW() - INTERVAL 12 DAY),
('REF-SEED-0003', 'CB2026000002', 'CB2026000001', 'TRANSFER_IN',   15000.00, 142500.00, 'Rent received',            NOW() - INTERVAL 12 DAY),
('REF-SEED-0004', 'CB2026000003', NULL,           'DEPOSIT',      265000.00, 265000.00, 'Client invoice payout',    NOW() - INTERVAL 10 DAY),
('REF-SEED-0005', 'CB2026000003', NULL,           'WITHDRAWAL',    55000.00, 210000.00, 'Vendor cash settlement',   NOW() - INTERVAL 5 DAY),
('REF-SEED-0006', 'CB2026000004', NULL,           'DEPOSIT',       32000.00,  32000.00, 'Salary credit',            NOW() - INTERVAL 3 DAY);

INSERT INTO fraud_alerts (transaction_id, account_number, rule_name, severity, reason, status) VALUES
(5, 'CB2026000003', 'HIGH_VALUE_THRESHOLD', 'HIGH', 'Single debit of Rs. 55000.00 exceeded threshold of Rs. 50000.00', 'OPEN');
