package com.eventbooking.bookingservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record CreateBookingRequest(
        @NotBlank(message = "Event id is required")
        String eventId,

        @NotNull(message = "Ticket count is required")
        @Min(value = 1, message = "Ticket count must be at least 1")
        @Max(value = 5, message = "Ticket count must not exceed 5")
        Integer ticketCount
) {
}
