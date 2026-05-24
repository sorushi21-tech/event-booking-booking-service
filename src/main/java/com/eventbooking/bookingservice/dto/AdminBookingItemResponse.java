package com.eventbooking.bookingservice.dto;

import com.eventbooking.bookingservice.model.BookingStatus;

import java.time.Instant;

public record AdminBookingItemResponse(
        String bookingId,
        String userId,
        String userName,
        String userEmail,
        Integer ticketCount,
        BookingStatus status,
        Instant bookedAt
) {
}
