package com.eventbooking.bookingservice.client.dto;

public record AuthValidationResponse(
        boolean valid,
        String userId,
        String email,
        String role
) {
}
