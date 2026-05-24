package com.eventbooking.bookingservice.dto;

import java.util.List;

public record AdminEventBookingsResponse(
        String eventId,
        String eventTitle,
        long totalBookings,
        int page,
        int size,
        List<AdminBookingItemResponse> bookings,
        int totalPages,
        boolean first,
        boolean last
) {
}
