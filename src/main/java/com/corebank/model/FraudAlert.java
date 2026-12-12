package com.corebank.model;

import java.time.LocalDateTime;

public class FraudAlert implements Comparable<FraudAlert> {

    public enum Severity {
        HIGH(3), MEDIUM(2), LOW(1);

        private final int weight;

        Severity(int weight) {
            this.weight = weight;
        }

        public int getWeight() {
            return weight;
        }
    }

    public enum AlertStatus {
        OPEN, RESOLVED
    }

    private long alertId;
    private long transactionId;
    private String accountNumber;
    private String ruleName;
    private Severity severity;
    private String reason;
    private AlertStatus status;
    private LocalDateTime createdAt;

    public FraudAlert() {
    }

    public FraudAlert(long transactionId, String accountNumber, String ruleName,
                      Severity severity, String reason) {
        this.transactionId = transactionId;
        this.accountNumber = accountNumber;
        this.ruleName = ruleName;
        this.severity = severity;
        this.reason = reason;
        this.status = AlertStatus.OPEN;
        this.createdAt = LocalDateTime.now();
    }

    @Override
    public int compareTo(FraudAlert other) {
        int severityCompare = Integer.compare(other.severity.getWeight(), this.severity.getWeight());
        if (severityCompare != 0) {
            return severityCompare;
        }
        if (this.createdAt == null || other.createdAt == null) {
            return Long.compare(other.alertId, this.alertId);
        }
        return other.createdAt.compareTo(this.createdAt);
    }

    public long getAlertId() {
        return alertId;
    }

    public void setAlertId(long alertId) {
        this.alertId = alertId;
    }

    public long getTransactionId() {
        return transactionId;
    }

    public void setTransactionId(long transactionId) {
        this.transactionId = transactionId;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public void setAccountNumber(String accountNumber) {
        this.accountNumber = accountNumber;
    }

    public String getRuleName() {
        return ruleName;
    }

    public void setRuleName(String ruleName) {
        this.ruleName = ruleName;
    }

    public Severity getSeverity() {
        return severity;
    }

    public void setSeverity(Severity severity) {
        this.severity = severity;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public AlertStatus getStatus() {
        return status;
    }

    public void setStatus(AlertStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
