package com.eventbooking.bookingservice.client.dto;

import java.time.LocalDateTime;

public record EventResponse(
        String id,
        String title,
        String description,
        String location,
        LocalDateTime eventDate,
        String status,
        Integer totalSeats,
        Integer availableSeats
) {
}
