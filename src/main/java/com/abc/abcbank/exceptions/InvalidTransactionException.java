package com.abc.abcbank.exceptions;

public class InvalidTransactionException extends RuntimeException{

    public InvalidTransactionException (String error) {
        super(error);
    }
}
