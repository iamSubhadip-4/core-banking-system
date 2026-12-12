package com.corebank.exception;

public class DatabaseOperationException extends BankingException {

    private static final long serialVersionUID = 1L;

    public DatabaseOperationException(String message, Throwable cause) {
        super(message, cause);
    }
}
