package com.corebank.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

public class SavingsAccount extends Account {

    public static final BigDecimal DEFAULT_INTEREST_RATE = new BigDecimal("4.00");
    public static final BigDecimal MINIMUM_BALANCE = new BigDecimal("1000.00");
    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    public SavingsAccount(String accountNumber, int customerId, BigDecimal balance,
                          AccountStatus status, BigDecimal interestRate, LocalDateTime createdAt) {
        super(accountNumber, customerId, balance, status, BigDecimal.ZERO,
                interestRate != null ? interestRate : DEFAULT_INTEREST_RATE, createdAt);
    }

    @Override
    public AccountType getAccountType() {
        return AccountType.SAVINGS;
    }

    @Override
    public BigDecimal calculateAnnualInterest() {
        if (getBalance().compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return getBalance()
                .multiply(getInterestRate())
                .divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    @Override
    public BigDecimal getMinimumBalance() {
        return MINIMUM_BALANCE;
    }
}
