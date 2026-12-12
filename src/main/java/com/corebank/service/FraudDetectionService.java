package com.corebank.service;

import com.corebank.dao.FraudAlertDAO;
import com.corebank.exception.DatabaseOperationException;
import com.corebank.model.FraudAlert;
import com.corebank.model.Transaction;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.PriorityQueue;

public class FraudDetectionService {

    public static final BigDecimal HIGH_VALUE_THRESHOLD = new BigDecimal("50000.00");
    public static final int VELOCITY_WINDOW_MINUTES = 2;
    public static final int MAX_OUTGOING_IN_WINDOW = 3;
    public static final BigDecimal DRAIN_MIN_BALANCE = new BigDecimal("10000.00");
    public static final BigDecimal DRAIN_RATIO_THRESHOLD = new BigDecimal("0.70");

    private final FraudAlertDAO fraudAlertDAO;
    private final List<FraudRule> rules;

    public FraudDetectionService(FraudAlertDAO fraudAlertDAO) {
        this.fraudAlertDAO = fraudAlertDAO;
        this.rules = Arrays.asList(
                highValueRule(),
                velocityRule(),
                highBalanceDrainRule()
        );
    }

    private FraudRule highValueRule() {
        return (tx, preBalance, recentOutgoing) -> {
            if (tx.isDebit() && tx.getAmount().compareTo(HIGH_VALUE_THRESHOLD) >= 0) {
                String reason = String.format("Single debit of Rs. %s reached threshold of Rs. %s",
                        tx.getAmount().toPlainString(), HIGH_VALUE_THRESHOLD.toPlainString());
                return Optional.of(new FraudAlert(
                        tx.getTransactionId(),
                        tx.getAccountNumber(),
                        "HIGH_VALUE_THRESHOLD",
                        FraudAlert.Severity.HIGH,
                        reason
                ));
            }
            return Optional.empty();
        };
    }

    private FraudRule velocityRule() {
        return (tx, preBalance, recentOutgoing) -> {
            if (!tx.isDebit()) {
                return Optional.empty();
            }
            LocalDateTime now = tx.getCreatedAt() != null ? tx.getCreatedAt() : LocalDateTime.now();
            long countInWindow = recentOutgoing.stream()
                    .filter(prev -> prev.getCreatedAt() != null
                            && Math.abs(Duration.between(prev.getCreatedAt(), now).toMinutes()) <= VELOCITY_WINDOW_MINUTES)
                    .count();

            if (countInWindow > MAX_OUTGOING_IN_WINDOW) {
                String reason = String.format("%d outgoing debits within %d minutes (limit: %d)",
                        countInWindow, VELOCITY_WINDOW_MINUTES, MAX_OUTGOING_IN_WINDOW);
                return Optional.of(new FraudAlert(
                        tx.getTransactionId(),
                        tx.getAccountNumber(),
                        "HIGH_VELOCITY_DEBITS",
                        FraudAlert.Severity.HIGH,
                        reason
                ));
            }
            return Optional.empty();
        };
    }

    private FraudRule highBalanceDrainRule() {
        return (tx, preBalance, recentOutgoing) -> {
            if (tx.isDebit() && preBalance.compareTo(DRAIN_MIN_BALANCE) >= 0) {
                BigDecimal ratio = tx.getAmount().divide(preBalance, 4, RoundingMode.HALF_UP);
                if (ratio.compareTo(DRAIN_RATIO_THRESHOLD) >= 0) {
                    BigDecimal pct = ratio.multiply(new BigDecimal("100")).setScale(1, RoundingMode.HALF_UP);
                    String reason = String.format("Debit of Rs. %s drained %s%% of Rs. %s balance",
                            tx.getAmount().toPlainString(), pct.toPlainString(), preBalance.toPlainString());
                    return Optional.of(new FraudAlert(
                            tx.getTransactionId(),
                            tx.getAccountNumber(),
                            "HIGH_BALANCE_DRAIN",
                            FraudAlert.Severity.MEDIUM,
                            reason
                    ));
                }
            }
            return Optional.empty();
        };
    }

    public List<FraudAlert> evaluateAndRecordAlerts(Connection conn, Transaction tx,
                                                    BigDecimal preBalance, List<Transaction> recentOutgoing)
            throws SQLException {
        List<FraudAlert> triggered = new ArrayList<>();
        for (FraudRule rule : rules) {
            Optional<FraudAlert> result = rule.evaluate(tx, preBalance, recentOutgoing);
            if (result.isPresent()) {
                FraudAlert saved = fraudAlertDAO.insertAlert(conn, result.get());
                triggered.add(saved);
            }
        }
        return triggered;
    }

    public List<FraudAlert> getPrioritizedOpenAlerts() throws DatabaseOperationException {
        List<FraudAlert> rawOpen = fraudAlertDAO.findOpenAlerts();
        PriorityQueue<FraudAlert> queue = new PriorityQueue<>(rawOpen);
        List<FraudAlert> ordered = new ArrayList<>(queue.size());
        while (!queue.isEmpty()) {
            ordered.add(queue.poll());
        }
        return ordered;
    }

    public boolean resolveAlert(long alertId) throws DatabaseOperationException {
        return fraudAlertDAO.resolveAlert(alertId);
    }
}
