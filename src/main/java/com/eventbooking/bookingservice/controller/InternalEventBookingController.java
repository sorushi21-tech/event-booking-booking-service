package com.eventbooking.bookingservice.controller;

import com.eventbooking.bookingservice.auth.AuthenticatedUserContext;
import com.eventbooking.bookingservice.client.dto.AuthValidationResponse;
import com.eventbooking.bookingservice.dto.ApiResponse;
import com.eventbooking.bookingservice.dto.EventBookingCancellationResponse;
import com.eventbooking.bookingservice.service.BookingService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/internal/events")
public class InternalEventBookingController {

    private final BookingService bookingService;
    private final AuthenticatedUserContext authenticatedUserContext;

    public InternalEventBookingController(BookingService bookingService, AuthenticatedUserContext authenticatedUserContext) {
        this.bookingService = bookingService;
        this.authenticatedUserContext = authenticatedUserContext;
    }

    @PutMapping("/{eventId}/cancel-bookings")
    public ApiResponse<EventBookingCancellationResponse> cancelBookingsForEvent(
            @PathVariable String eventId,
            HttpServletRequest servletRequest
    ) {
        return ApiResponse.success(
                "Event bookings cancelled successfully",
                bookingService.cancelConfirmedBookingsForEvent(eventId, currentUser(servletRequest))
        );
    }

    private AuthValidationResponse currentUser(HttpServletRequest servletRequest) {
        return authenticatedUserContext.currentUser(servletRequest);
    }
}
