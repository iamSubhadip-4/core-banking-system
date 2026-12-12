package com.corebank.dao;

import com.corebank.config.DatabaseConfig;
import com.corebank.exception.DatabaseOperationException;
import com.corebank.model.Transaction;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class TransactionDAO {

    private final DatabaseConfig dbConfig = DatabaseConfig.getInstance();

    public Transaction insertTransaction(Connection conn, Transaction tx) throws SQLException {
        String sql = "INSERT INTO transactions "
                   + "(reference_no, account_number, counterparty_account, transaction_type, amount, balance_after, description) "
                   + "VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, tx.getReferenceNo());
            ps.setString(2, tx.getAccountNumber());
            if (tx.getCounterpartyAccount() != null) {
                ps.setString(3, tx.getCounterpartyAccount());
            } else {
                ps.setNull(3, Types.VARCHAR);
            }
            ps.setString(4, tx.getTransactionType().name());
            ps.setBigDecimal(5, tx.getAmount());
            ps.setBigDecimal(6, tx.getBalanceAfter());
            ps.setString(7, tx.getDescription());

            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    tx.setTransactionId(keys.getLong(1));
                }
            }
            return tx;
        }
    }

    public List<Transaction> findByAccountNumber(String accountNumber) throws DatabaseOperationException {
        String sql = "SELECT transaction_id, reference_no, account_number, counterparty_account, "
                   + "transaction_type, amount, balance_after, description, created_at "
                   + "FROM transactions WHERE account_number = ? ORDER BY created_at DESC, transaction_id DESC";
        List<Transaction> transactions = new ArrayList<>();
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, accountNumber);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    transactions.add(mapRow(rs));
                }
            }
            return transactions;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Error fetching transactions for " + accountNumber, e);
        }
    }

    public List<Transaction> findRecentOutgoingTransactions(Connection conn, String accountNumber, int minutesWindow)
            throws SQLException {
        String sql = "SELECT transaction_id, reference_no, account_number, counterparty_account, "
                   + "transaction_type, amount, balance_after, description, created_at "
                   + "FROM transactions "
                   + "WHERE account_number = ? "
                   + "  AND transaction_type IN ('WITHDRAWAL', 'TRANSFER_OUT') "
                   + "  AND created_at >= ? "
                   + "ORDER BY created_at DESC";
        List<Transaction> recent = new ArrayList<>();
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(minutesWindow);
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, accountNumber);
            ps.setTimestamp(2, Timestamp.valueOf(cutoff));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    recent.add(mapRow(rs));
                }
            }
        }
        return recent;
    }

    public List<Transaction> findAll() throws DatabaseOperationException {
        String sql = "SELECT transaction_id, reference_no, account_number, counterparty_account, "
                   + "transaction_type, amount, balance_after, description, created_at "
                   + "FROM transactions ORDER BY created_at DESC, transaction_id DESC";
        List<Transaction> transactions = new ArrayList<>();
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                transactions.add(mapRow(rs));
            }
            return transactions;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Error fetching transactions", e);
        }
    }

    private Transaction mapRow(ResultSet rs) throws SQLException {
        Transaction tx = new Transaction();
        tx.setTransactionId(rs.getLong("transaction_id"));
        tx.setReferenceNo(rs.getString("reference_no"));
        tx.setAccountNumber(rs.getString("account_number"));
        tx.setCounterpartyAccount(rs.getString("counterparty_account"));
        tx.setTransactionType(Transaction.TransactionType.valueOf(rs.getString("transaction_type")));
        tx.setAmount(rs.getBigDecimal("amount"));
        tx.setBalanceAfter(rs.getBigDecimal("balance_after"));
        tx.setDescription(rs.getString("description"));
        Timestamp ts = rs.getTimestamp("created_at");
        tx.setCreatedAt(ts != null ? ts.toLocalDateTime() : LocalDateTime.now());
        return tx;
    }
}
