package com.eventbooking.bookingservice.dto;

import java.util.List;

public record ErrorResponse(
        boolean success,
        String message,
        List<String> errors
) {
    public static ErrorResponse of(String message, List<String> errors) {
        return new ErrorResponse(false, message, errors == null ? List.of() : errors);
    }
}
