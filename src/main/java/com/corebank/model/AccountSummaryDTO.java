package com.corebank.model;

import java.math.BigDecimal;

public class AccountSummaryDTO {

    private final String accountNumber;
    private final int customerId;
    private final String customerName;
    private final String email;
    private final String accountType;
    private final BigDecimal balance;
    private final String status;
    private final int totalTransactions;
    private final BigDecimal totalVolume;

    public AccountSummaryDTO(String accountNumber, int customerId, String customerName,
                             String email, String accountType, BigDecimal balance,
                             String status, int totalTransactions, BigDecimal totalVolume) {
        this.accountNumber = accountNumber;
        this.customerId = customerId;
        this.customerName = customerName;
        this.email = email;
        this.accountType = accountType;
        this.balance = balance;
        this.status = status;
        this.totalTransactions = totalTransactions;
        this.totalVolume = totalVolume;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public int getCustomerId() {
        return customerId;
    }

    public String getCustomerName() {
        return customerName;
    }

    public String getEmail() {
        return email;
    }

    public String getAccountType() {
        return accountType;
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public String getStatus() {
        return status;
    }

    public int getTotalTransactions() {
        return totalTransactions;
    }

    public BigDecimal getTotalVolume() {
        return totalVolume;
    }
}
