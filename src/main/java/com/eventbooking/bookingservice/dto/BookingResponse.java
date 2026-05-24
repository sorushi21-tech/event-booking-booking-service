package com.eventbooking.bookingservice.dto;

import com.eventbooking.bookingservice.model.BookingStatus;

import java.time.Instant;
import java.time.LocalDateTime;

public record BookingResponse(
        String id,
        String userId,
        String userEmail,
        String eventId,
        String eventTitle,
        LocalDateTime eventDate,
        Integer seatCount,
        BookingStatus status,
        Instant bookedAt
) {
}
