package com.eventbooking.bookingservice.client.exception;

public class ClientServiceUnavailableException extends RuntimeException {

    public ClientServiceUnavailableException(String message) {
        super(message);
    }

    public ClientServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
