package com.corebank.dao;

import com.corebank.config.DatabaseConfig;
import com.corebank.exception.DatabaseOperationException;
import com.corebank.model.Account;
import com.corebank.model.AccountSummaryDTO;
import com.corebank.model.CurrentAccount;
import com.corebank.model.SavingsAccount;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class AccountDAO {

    private final DatabaseConfig dbConfig = DatabaseConfig.getInstance();

    public Account createAccount(Connection conn, Account account) throws SQLException {
        String sql = "INSERT INTO accounts (account_number, customer_id, account_type, balance, status, overdraft_limit, interest_rate) "
                   + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, account.getAccountNumber());
            ps.setInt(2, account.getCustomerId());
            ps.setString(3, account.getAccountType().name());
            ps.setBigDecimal(4, account.getBalance());
            ps.setString(5, account.getStatus().name());
            ps.setBigDecimal(6, account.getOverdraftLimit());
            ps.setBigDecimal(7, account.getInterestRate());
            ps.executeUpdate();
            return account;
        }
    }

    public Optional<Account> findByAccountNumber(String accountNumber) throws DatabaseOperationException {
        String sql = "SELECT account_number, customer_id, account_type, balance, status, overdraft_limit, interest_rate, created_at "
                   + "FROM accounts WHERE account_number = ?";
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, accountNumber);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        } catch (SQLException e) {
            throw new DatabaseOperationException("Error finding account " + accountNumber, e);
        }
    }

    public Optional<Account> findByAccountNumberForUpdate(Connection conn, String accountNumber) throws SQLException {
        String sql = "SELECT account_number, customer_id, account_type, balance, status, overdraft_limit, interest_rate, created_at "
                   + "FROM accounts WHERE account_number = ? FOR UPDATE";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, accountNumber);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    return Optional.of(mapRow(rs));
                }
                return Optional.empty();
            }
        }
    }

    public void updateBalance(Connection conn, String accountNumber, BigDecimal newBalance) throws SQLException {
        String sql = "UPDATE accounts SET balance = ? WHERE account_number = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setBigDecimal(1, newBalance);
            ps.setString(2, accountNumber);
            ps.executeUpdate();
        }
    }

    public void updateStatus(String accountNumber, Account.AccountStatus newStatus) throws DatabaseOperationException {
        String sql = "UPDATE accounts SET status = ? WHERE account_number = ?";
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, newStatus.name());
            ps.setString(2, accountNumber);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseOperationException("Error updating status for account " + accountNumber, e);
        }
    }

    public List<Account> findAll() throws DatabaseOperationException {
        String sql = "SELECT account_number, customer_id, account_type, balance, status, overdraft_limit, interest_rate, created_at "
                   + "FROM accounts ORDER BY account_number";
        List<Account> accounts = new ArrayList<>();
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                accounts.add(mapRow(rs));
            }
            return accounts;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Error listing accounts", e);
        }
    }

    public List<AccountSummaryDTO> findAccountSummaries() throws DatabaseOperationException {
        String sql = "SELECT account_number, customer_id, customer_name, email, account_type, "
                   + "balance, status, total_transactions, total_volume "
                   + "FROM v_account_summary ORDER BY account_number";
        List<AccountSummaryDTO> summaries = new ArrayList<>();
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                summaries.add(new AccountSummaryDTO(
                        rs.getString("account_number"),
                        rs.getInt("customer_id"),
                        rs.getString("customer_name"),
                        rs.getString("email"),
                        rs.getString("account_type"),
                        rs.getBigDecimal("balance"),
                        rs.getString("status"),
                        rs.getInt("total_transactions"),
                        rs.getBigDecimal("total_volume")
                ));
            }
            return summaries;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Error loading account summaries", e);
        }
    }

    public String generateNextAccountNumber(Connection conn) throws SQLException {
        String sql = "SELECT MAX(CAST(SUBSTRING(account_number, 7) AS UNSIGNED)) AS max_seq "
                   + "FROM accounts WHERE account_number LIKE 'CB2026%'";
        long nextSeq = 1;
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (rs.next()) {
                long currentMax = rs.getLong("max_seq");
                if (!rs.wasNull()) {
                    nextSeq = currentMax + 1;
                }
            }
        }
        return String.format("CB2026%06d", nextSeq);
    }

    private Account mapRow(ResultSet rs) throws SQLException {
        String accountNumber = rs.getString("account_number");
        int customerId = rs.getInt("customer_id");
        Account.AccountType type = Account.AccountType.valueOf(rs.getString("account_type"));
        BigDecimal balance = rs.getBigDecimal("balance");
        Account.AccountStatus status = Account.AccountStatus.valueOf(rs.getString("status"));
        BigDecimal overdraft = rs.getBigDecimal("overdraft_limit");
        BigDecimal interestRate = rs.getBigDecimal("interest_rate");
        Timestamp ts = rs.getTimestamp("created_at");
        LocalDateTime createdAt = ts != null ? ts.toLocalDateTime() : LocalDateTime.now();

        if (type == Account.AccountType.SAVINGS) {
            return new SavingsAccount(accountNumber, customerId, balance, status, interestRate, createdAt);
        }
        return new CurrentAccount(accountNumber, customerId, balance, status, overdraft, createdAt);
    }
}
