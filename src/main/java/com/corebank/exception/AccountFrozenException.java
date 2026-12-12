package com.corebank.exception;

public class AccountFrozenException extends BankingException {

    private static final long serialVersionUID = 1L;

    public AccountFrozenException(String accountNumber, String status) {
        super("Account " + accountNumber + " is currently " + status + ".");
    }
}
