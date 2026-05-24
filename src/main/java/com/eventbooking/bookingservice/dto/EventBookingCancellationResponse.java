package com.eventbooking.bookingservice.dto;

public record EventBookingCancellationResponse(
        String eventId,
        long cancelledBookings
) {
}
