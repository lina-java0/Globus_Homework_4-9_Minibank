package com.minibank.exception.custom_exceptions;

public class LargeTransferException extends RuntimeException {

    public LargeTransferException(String message) {
        super(message);
    }
}
