package com.minibank.exception.custom_exceptions;

public class TransactionEventSerializationException extends RuntimeException {

    public TransactionEventSerializationException(String message, Throwable cause) {
        super(message, cause);
    }
}