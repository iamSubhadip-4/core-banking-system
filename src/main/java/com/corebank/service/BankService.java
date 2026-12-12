package com.corebank.service;

import com.corebank.config.DatabaseConfig;
import com.corebank.dao.AccountDAO;
import com.corebank.dao.CustomerDAO;
import com.corebank.dao.TransactionDAO;
import com.corebank.exception.AccountFrozenException;
import com.corebank.exception.AccountNotFoundException;
import com.corebank.exception.BankingException;
import com.corebank.exception.DatabaseOperationException;
import com.corebank.exception.InsufficientFundsException;
import com.corebank.exception.InvalidAmountException;
import com.corebank.model.Account;
import com.corebank.model.AccountSummaryDTO;
import com.corebank.model.CurrentAccount;
import com.corebank.model.Customer;
import com.corebank.model.FraudAlert;
import com.corebank.model.SavingsAccount;
import com.corebank.model.Transaction;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public class BankService {

    private final DatabaseConfig dbConfig = DatabaseConfig.getInstance();
    private final CustomerDAO customerDAO;
    private final AccountDAO accountDAO;
    private final TransactionDAO transactionDAO;
    private final FraudDetectionService fraudDetectionService;

    public BankService(CustomerDAO customerDAO, AccountDAO accountDAO,
                       TransactionDAO transactionDAO, FraudDetectionService fraudDetectionService) {
        this.customerDAO = customerDAO;
        this.accountDAO = accountDAO;
        this.transactionDAO = transactionDAO;
        this.fraudDetectionService = fraudDetectionService;
    }

    public Customer registerCustomer(String fullName, String email, String phone, String panNumber)
            throws BankingException {
        if (fullName == null || fullName.trim().isEmpty()) {
            throw new BankingException("Full name cannot be empty.");
        }
        if (email == null || !email.contains("@")) {
            throw new BankingException("Invalid email address.");
        }
        if (phone == null || !phone.trim().matches("^[0-9]{10}$")) {
            throw new BankingException("Phone number must be 10 digits.");
        }
        if (panNumber == null || !panNumber.trim().toUpperCase().matches("^[A-Z]{5}[0-9]{4}[A-Z]$")) {
            throw new BankingException("Invalid PAN format (expected e.g. ABCDE1234F).");
        }

        Customer customer = new Customer(fullName.trim(), email.trim().toLowerCase(),
                phone.trim(), panNumber.trim().toUpperCase());
        return customerDAO.createCustomer(customer);
    }

    public Account openAccount(int customerId, Account.AccountType type, BigDecimal initialDeposit)
            throws BankingException {
        if (!customerDAO.findById(customerId).isPresent()) {
            throw new BankingException("Customer ID " + customerId + " not found.");
        }
        if (initialDeposit == null || initialDeposit.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidAmountException("Initial deposit cannot be negative.");
        }
        if (type == Account.AccountType.SAVINGS && initialDeposit.compareTo(SavingsAccount.MINIMUM_BALANCE) < 0) {
            throw new InvalidAmountException("Savings account requires minimum opening deposit of Rs. "
                    + SavingsAccount.MINIMUM_BALANCE.toPlainString());
        }

        BigDecimal scaledDeposit = initialDeposit.setScale(2, RoundingMode.HALF_UP);
        Connection conn = null;
        try {
            conn = dbConfig.getConnection();
            conn.setAutoCommit(false);

            String accountNumber = accountDAO.generateNextAccountNumber(conn);
            Account account = (type == Account.AccountType.SAVINGS)
                    ? new SavingsAccount(accountNumber, customerId, scaledDeposit,
                            Account.AccountStatus.ACTIVE, SavingsAccount.DEFAULT_INTEREST_RATE, LocalDateTime.now())
                    : new CurrentAccount(accountNumber, customerId, scaledDeposit,
                            Account.AccountStatus.ACTIVE, CurrentAccount.DEFAULT_OVERDRAFT_LIMIT, LocalDateTime.now());

            accountDAO.createAccount(conn, account);

            if (scaledDeposit.compareTo(BigDecimal.ZERO) > 0) {
                Transaction openingTx = new Transaction(
                        generateReferenceNo(),
                        accountNumber,
                        null,
                        Transaction.TransactionType.DEPOSIT,
                        scaledDeposit,
                        scaledDeposit,
                        "Opening Deposit"
                );
                transactionDAO.insertTransaction(conn, openingTx);
            }

            conn.commit();
            return account;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new DatabaseOperationException("Failed to open account: " + e.getMessage(), e);
        } finally {
            closeQuietly(conn);
        }
    }

    public Transaction deposit(String accountNumber, BigDecimal amount, String description)
            throws BankingException {
        validatePositiveAmount(amount);
        BigDecimal scaledAmount = amount.setScale(2, RoundingMode.HALF_UP);

        Connection conn = null;
        try {
            conn = dbConfig.getConnection();
            conn.setAutoCommit(false);

            Account account = accountDAO.findByAccountNumberForUpdate(conn, accountNumber)
                    .orElseThrow(() -> new AccountNotFoundException(accountNumber));
            ensureActive(account);

            BigDecimal newBalance = account.getBalance().add(scaledAmount);
            accountDAO.updateBalance(conn, accountNumber, newBalance);

            Transaction tx = new Transaction(
                    generateReferenceNo(),
                    accountNumber,
                    null,
                    Transaction.TransactionType.DEPOSIT,
                    scaledAmount,
                    newBalance,
                    sanitizeDescription(description, "Cash Deposit")
            );
            transactionDAO.insertTransaction(conn, tx);

            conn.commit();
            return tx;
        } catch (BankingException e) {
            rollbackQuietly(conn);
            throw e;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new DatabaseOperationException("Deposit failed: " + e.getMessage(), e);
        } finally {
            closeQuietly(conn);
        }
    }

    public Transaction withdraw(String accountNumber, BigDecimal amount, String description)
            throws BankingException {
        validatePositiveAmount(amount);
        BigDecimal scaledAmount = amount.setScale(2, RoundingMode.HALF_UP);

        Connection conn = null;
        try {
            conn = dbConfig.getConnection();
            conn.setAutoCommit(false);

            Account account = accountDAO.findByAccountNumberForUpdate(conn, accountNumber)
                    .orElseThrow(() -> new AccountNotFoundException(accountNumber));
            ensureActive(account);

            BigDecimal maxWithdrawable = account.getMaxWithdrawableAmount();
            if (scaledAmount.compareTo(maxWithdrawable) > 0) {
                throw new InsufficientFundsException(accountNumber, scaledAmount, maxWithdrawable);
            }

            BigDecimal preBalance = account.getBalance();
            BigDecimal newBalance = preBalance.subtract(scaledAmount);
            accountDAO.updateBalance(conn, accountNumber, newBalance);

            Transaction tx = new Transaction(
                    generateReferenceNo(),
                    accountNumber,
                    null,
                    Transaction.TransactionType.WITHDRAWAL,
                    scaledAmount,
                    newBalance,
                    sanitizeDescription(description, "Cash Withdrawal")
            );
            transactionDAO.insertTransaction(conn, tx);

            List<Transaction> recentOutgoing = transactionDAO.findRecentOutgoingTransactions(
                    conn, accountNumber, FraudDetectionService.VELOCITY_WINDOW_MINUTES);
            fraudDetectionService.evaluateAndRecordAlerts(conn, tx, preBalance, recentOutgoing);

            conn.commit();
            return tx;
        } catch (BankingException e) {
            rollbackQuietly(conn);
            throw e;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new DatabaseOperationException("Withdrawal failed: " + e.getMessage(), e);
        } finally {
            closeQuietly(conn);
        }
    }

    public TransferResult transferFunds(String fromAccountNo, String toAccountNo,
                                        BigDecimal amount, String description) throws BankingException {
        validatePositiveAmount(amount);
        if (fromAccountNo == null || toAccountNo == null || fromAccountNo.equals(toAccountNo)) {
            throw new BankingException("Source and destination accounts must be valid and different.");
        }

        BigDecimal scaledAmount = amount.setScale(2, RoundingMode.HALF_UP);
        String refNo = generateReferenceNo();

        Connection conn = null;
        try {
            conn = dbConfig.getConnection();
            conn.setAutoCommit(false);

            // Lock accounts in consistent lexicographical order to avoid deadlocks
            String firstLock = fromAccountNo.compareTo(toAccountNo) < 0 ? fromAccountNo : toAccountNo;
            String secondLock = fromAccountNo.compareTo(toAccountNo) < 0 ? toAccountNo : fromAccountNo;

            Account firstAccount = accountDAO.findByAccountNumberForUpdate(conn, firstLock)
                    .orElseThrow(() -> new AccountNotFoundException(firstLock));
            Account secondAccount = accountDAO.findByAccountNumberForUpdate(conn, secondLock)
                    .orElseThrow(() -> new AccountNotFoundException(secondLock));

            Account source = fromAccountNo.equals(firstLock) ? firstAccount : secondAccount;
            Account target = toAccountNo.equals(firstLock) ? firstAccount : secondAccount;

            ensureActive(source);
            ensureActive(target);

            BigDecimal maxWithdrawable = source.getMaxWithdrawableAmount();
            if (scaledAmount.compareTo(maxWithdrawable) > 0) {
                throw new InsufficientFundsException(fromAccountNo, scaledAmount, maxWithdrawable);
            }

            BigDecimal sourcePreBalance = source.getBalance();
            BigDecimal sourceNewBalance = sourcePreBalance.subtract(scaledAmount);
            BigDecimal targetNewBalance = target.getBalance().add(scaledAmount);

            accountDAO.updateBalance(conn, source.getAccountNumber(), sourceNewBalance);
            accountDAO.updateBalance(conn, target.getAccountNumber(), targetNewBalance);

            String note = sanitizeDescription(description, "Fund Transfer");

            Transaction debitTx = new Transaction(
                    refNo,
                    source.getAccountNumber(),
                    target.getAccountNumber(),
                    Transaction.TransactionType.TRANSFER_OUT,
                    scaledAmount,
                    sourceNewBalance,
                    note + " -> " + target.getAccountNumber()
            );
            transactionDAO.insertTransaction(conn, debitTx);

            Transaction creditTx = new Transaction(
                    refNo,
                    target.getAccountNumber(),
                    source.getAccountNumber(),
                    Transaction.TransactionType.TRANSFER_IN,
                    scaledAmount,
                    targetNewBalance,
                    note + " <- " + source.getAccountNumber()
            );
            transactionDAO.insertTransaction(conn, creditTx);

            List<Transaction> recentOutgoing = transactionDAO.findRecentOutgoingTransactions(
                    conn, source.getAccountNumber(), FraudDetectionService.VELOCITY_WINDOW_MINUTES);
            List<FraudAlert> alerts = fraudDetectionService.evaluateAndRecordAlerts(
                    conn, debitTx, sourcePreBalance, recentOutgoing);

            conn.commit();
            return new TransferResult(refNo, sourceNewBalance, targetNewBalance, alerts);
        } catch (BankingException e) {
            rollbackQuietly(conn);
            throw e;
        } catch (SQLException e) {
            rollbackQuietly(conn);
            throw new DatabaseOperationException("Transfer failed: " + e.getMessage(), e);
        } finally {
            closeQuietly(conn);
        }
    }

    public int creditAnnualInterestToAllEligibleAccounts() throws BankingException {
        List<Account> allAccounts = accountDAO.findAll();
        int creditedCount = 0;

        for (Account acc : allAccounts) {
            if (!acc.isActive()) {
                continue;
            }
            if (acc.calculateAnnualInterest().compareTo(BigDecimal.ZERO) <= 0) {
                continue;
            }

            Connection conn = null;
            try {
                conn = dbConfig.getConnection();
                conn.setAutoCommit(false);

                Account locked = accountDAO.findByAccountNumberForUpdate(conn, acc.getAccountNumber())
                        .orElseThrow(() -> new AccountNotFoundException(acc.getAccountNumber()));
                BigDecimal updatedInterest = locked.calculateAnnualInterest();
                if (locked.isActive() && updatedInterest.compareTo(BigDecimal.ZERO) > 0) {
                    BigDecimal newBalance = locked.getBalance().add(updatedInterest);
                    accountDAO.updateBalance(conn, locked.getAccountNumber(), newBalance);
                    Transaction interestTx = new Transaction(
                            generateReferenceNo(),
                            locked.getAccountNumber(),
                            null,
                            Transaction.TransactionType.INTEREST_CREDIT,
                            updatedInterest,
                            newBalance,
                            String.format("Annual Interest @ %s%%", locked.getInterestRate().toPlainString())
                    );
                    transactionDAO.insertTransaction(conn, interestTx);
                    creditedCount++;
                }
                conn.commit();
            } catch (SQLException e) {
                rollbackQuietly(conn);
                throw new DatabaseOperationException("Interest credit failed for " + acc.getAccountNumber(), e);
            } finally {
                closeQuietly(conn);
            }
        }
        return creditedCount;
    }

    public void updateAccountStatus(String accountNumber, Account.AccountStatus newStatus) throws BankingException {
        accountDAO.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(accountNumber));
        accountDAO.updateStatus(accountNumber, newStatus);
    }

    public Account getAccountDetails(String accountNumber) throws BankingException {
        return accountDAO.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(accountNumber));
    }

    public List<Customer> getAllCustomers() throws BankingException {
        return customerDAO.findAll();
    }

    public List<AccountSummaryDTO> getAllAccountSummaries() throws BankingException {
        return accountDAO.findAccountSummaries();
    }

    public List<Transaction> getTransactionHistory(String accountNumber) throws BankingException {
        accountDAO.findByAccountNumber(accountNumber)
                .orElseThrow(() -> new AccountNotFoundException(accountNumber));
        return transactionDAO.findByAccountNumber(accountNumber);
    }

    public List<FraudAlert> getPrioritizedFraudAlerts() throws BankingException {
        return fraudDetectionService.getPrioritizedOpenAlerts();
    }

    public boolean resolveFraudAlert(long alertId) throws BankingException {
        return fraudDetectionService.resolveAlert(alertId);
    }

    private void validatePositiveAmount(BigDecimal amount) throws InvalidAmountException {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidAmountException("Amount must be greater than Rs. 0.00.");
        }
    }

    private void ensureActive(Account account) throws AccountFrozenException {
        if (!account.isActive()) {
            throw new AccountFrozenException(account.getAccountNumber(), account.getStatus().name());
        }
    }

    private String sanitizeDescription(String description, String fallback) {
        return (description == null || description.trim().isEmpty()) ? fallback : description.trim();
    }

    private String generateReferenceNo() {
        return "TXN-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private void rollbackQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.rollback();
            } catch (SQLException ignored) {
            }
        }
    }

    private void closeQuietly(Connection conn) {
        if (conn != null) {
            try {
                conn.setAutoCommit(true);
                conn.close();
            } catch (SQLException ignored) {
            }
        }
    }

    public static class TransferResult {
        private final String referenceNo;
        private final BigDecimal sourceNewBalance;
        private final BigDecimal targetNewBalance;
        private final List<FraudAlert> triggeredAlerts;

        public TransferResult(String referenceNo, BigDecimal sourceNewBalance,
                              BigDecimal targetNewBalance, List<FraudAlert> triggeredAlerts) {
            this.referenceNo = referenceNo;
            this.sourceNewBalance = sourceNewBalance;
            this.targetNewBalance = targetNewBalance;
            this.triggeredAlerts = triggeredAlerts;
        }

        public String getReferenceNo() {
            return referenceNo;
        }

        public BigDecimal getSourceNewBalance() {
            return sourceNewBalance;
        }

        public BigDecimal getTargetNewBalance() {
            return targetNewBalance;
        }

        public List<FraudAlert> getTriggeredAlerts() {
            return triggeredAlerts;
        }
    }
}
