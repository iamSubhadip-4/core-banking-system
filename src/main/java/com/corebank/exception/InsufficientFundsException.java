package com.corebank.exception;

import java.math.BigDecimal;

public class InsufficientFundsException extends BankingException {

    private static final long serialVersionUID = 1L;

    public InsufficientFundsException(String accountNumber, BigDecimal requested, BigDecimal available) {
        super(String.format("Insufficient funds in %s. Requested: Rs. %s, Available: Rs. %s",
                accountNumber, requested.toPlainString(), available.toPlainString()));
    }
}
