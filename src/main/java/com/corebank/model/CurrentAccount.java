package com.corebank.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

public class CurrentAccount extends Account {

    public static final BigDecimal DEFAULT_OVERDRAFT_LIMIT = new BigDecimal("25000.00");

    public CurrentAccount(String accountNumber, int customerId, BigDecimal balance,
                          AccountStatus status, BigDecimal overdraftLimit, LocalDateTime createdAt) {
        super(accountNumber, customerId, balance, status,
                overdraftLimit != null ? overdraftLimit : DEFAULT_OVERDRAFT_LIMIT,
                BigDecimal.ZERO, createdAt);
    }

    @Override
    public AccountType getAccountType() {
        return AccountType.CURRENT;
    }

    @Override
    public BigDecimal calculateAnnualInterest() {
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public BigDecimal getMinimumBalance() {
        return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    }
}
