package com.eventbooking.bookingservice.client.dto;

public record UserSummaryResponse(
        String userId,
        String name,
        String email,
        String role
) {
}
