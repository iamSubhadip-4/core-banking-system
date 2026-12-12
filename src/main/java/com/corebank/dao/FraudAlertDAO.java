package com.corebank.dao;

import com.corebank.config.DatabaseConfig;
import com.corebank.exception.DatabaseOperationException;
import com.corebank.model.FraudAlert;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class FraudAlertDAO {

    private final DatabaseConfig dbConfig = DatabaseConfig.getInstance();

    public FraudAlert insertAlert(Connection conn, FraudAlert alert) throws SQLException {
        String sql = "INSERT INTO fraud_alerts (transaction_id, account_number, rule_name, severity, reason, status) "
                   + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, alert.getTransactionId());
            ps.setString(2, alert.getAccountNumber());
            ps.setString(3, alert.getRuleName());
            ps.setString(4, alert.getSeverity().name());
            ps.setString(5, alert.getReason());
            ps.setString(6, alert.getStatus().name());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    alert.setAlertId(keys.getLong(1));
                }
            }
            return alert;
        }
    }

    public List<FraudAlert> findOpenAlerts() throws DatabaseOperationException {
        String sql = "SELECT alert_id, transaction_id, account_number, rule_name, severity, reason, status, created_at "
                   + "FROM fraud_alerts WHERE status = 'OPEN'";
        List<FraudAlert> alerts = new ArrayList<>();
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                alerts.add(mapRow(rs));
            }
            return alerts;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Error fetching open fraud alerts", e);
        }
    }

    public boolean resolveAlert(long alertId) throws DatabaseOperationException {
        String sql = "UPDATE fraud_alerts SET status = 'RESOLVED' WHERE alert_id = ? AND status = 'OPEN'";
        try (Connection conn = dbConfig.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setLong(1, alertId);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw new DatabaseOperationException("Error resolving alert " + alertId, e);
        }
    }

    private FraudAlert mapRow(ResultSet rs) throws SQLException {
        FraudAlert alert = new FraudAlert();
        alert.setAlertId(rs.getLong("alert_id"));
        alert.setTransactionId(rs.getLong("transaction_id"));
        alert.setAccountNumber(rs.getString("account_number"));
        alert.setRuleName(rs.getString("rule_name"));
        alert.setSeverity(FraudAlert.Severity.valueOf(rs.getString("severity")));
        alert.setReason(rs.getString("reason"));
        alert.setStatus(FraudAlert.AlertStatus.valueOf(rs.getString("status")));
        Timestamp ts = rs.getTimestamp("created_at");
        alert.setCreatedAt(ts != null ? ts.toLocalDateTime() : LocalDateTime.now());
        return alert;
    }
}
