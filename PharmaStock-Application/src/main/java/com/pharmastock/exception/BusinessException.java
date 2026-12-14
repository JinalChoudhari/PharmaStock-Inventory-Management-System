package com.pharmastock.exception;

/** Thrown when a business rule is violated; the message is safe to show to the user. */
public class BusinessException extends RuntimeException {
    public BusinessException(String message) {
        super(message);
    }
}
