package com.innowise.paymentService.exception;

public class RandomNumberServiceUnavailableException extends RuntimeException {

    private static final String DEFAULT_MESSAGE = "Random number service is unavailable, payment was not created";

    public RandomNumberServiceUnavailableException(Throwable cause) {
        super(DEFAULT_MESSAGE, cause);
    }

    public RandomNumberServiceUnavailableException(String reason) {
        super(DEFAULT_MESSAGE + ": " + reason);
    }
}
