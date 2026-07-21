package com.banking.exceptions;

public class LimitExceededException extends BusinessException {
    public LimitExceededException(String message) {
        super(429, message);
    }
}
