package com.corebank.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

public abstract class Account {

    public enum AccountType {
        SAVINGS, CURRENT
    }

    public enum AccountStatus {
        ACTIVE, FROZEN, CLOSED
    }

    private String accountNumber;
    private int customerId;
    private BigDecimal balance;
    private AccountStatus status;
    private BigDecimal overdraftLimit;
    private BigDecimal interestRate;
    private LocalDateTime createdAt;

    protected Account(String accountNumber, int customerId, BigDecimal balance,
                      AccountStatus status, BigDecimal overdraftLimit,
                      BigDecimal interestRate, LocalDateTime createdAt) {
        this.accountNumber = accountNumber;
        this.customerId = customerId;
        this.balance = balance.setScale(2, RoundingMode.HALF_UP);
        this.status = status;
        this.overdraftLimit = overdraftLimit.setScale(2, RoundingMode.HALF_UP);
        this.interestRate = interestRate.setScale(2, RoundingMode.HALF_UP);
        this.createdAt = createdAt;
    }

    public abstract AccountType getAccountType();

    public abstract BigDecimal calculateAnnualInterest();

    public abstract BigDecimal getMinimumBalance();

    public BigDecimal getMaxWithdrawableAmount() {
        BigDecimal maxAvailable = balance.add(overdraftLimit).subtract(getMinimumBalance());
        return maxAvailable.compareTo(BigDecimal.ZERO) > 0
                ? maxAvailable.setScale(2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    public boolean isActive() {
        return status == AccountStatus.ACTIVE;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public void setAccountNumber(String accountNumber) {
        this.accountNumber = accountNumber;
    }

    public int getCustomerId() {
        return customerId;
    }

    public void setCustomerId(int customerId) {
        this.customerId = customerId;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public void setBalance(BigDecimal balance) {
        this.balance = balance.setScale(2, RoundingMode.HALF_UP);
    }

    public AccountStatus getStatus() {
        return status;
    }

    public void setStatus(AccountStatus status) {
        this.status = status;
    }

    public BigDecimal getOverdraftLimit() {
        return overdraftLimit;
    }

    public void setOverdraftLimit(BigDecimal overdraftLimit) {
        this.overdraftLimit = overdraftLimit.setScale(2, RoundingMode.HALF_UP);
    }

    public BigDecimal getInterestRate() {
        return interestRate;
    }

    public void setInterestRate(BigDecimal interestRate) {
        this.interestRate = interestRate.setScale(2, RoundingMode.HALF_UP);
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    @Override
    public String toString() {
        return String.format("%s[no=%s, customerId=%d, balance=Rs. %s, status=%s]",
                getAccountType(), accountNumber, customerId, balance.toPlainString(), status);
    }
}
