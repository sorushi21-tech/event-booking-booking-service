package com.eventbooking.bookingservice.client.exception;

public class ClientUnauthorizedException extends RuntimeException {

    public ClientUnauthorizedException(String message) {
        super(message);
    }
}
