package com.eventbooking.bookingservice.client.dto;

import java.util.List;

public record ClientErrorResponse(
        boolean success,
        String message,
        List<String> errors
) {
}
