package com.eventbooking.bookingservice.controller;

import com.eventbooking.bookingservice.auth.AuthenticatedUserContext;
import com.eventbooking.bookingservice.client.dto.AuthValidationResponse;
import com.eventbooking.bookingservice.dto.AdminEventBookingsResponse;
import com.eventbooking.bookingservice.dto.ApiResponse;
import com.eventbooking.bookingservice.service.BookingService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpHeaders;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/events")
@Validated
public class AdminBookingController {

    private final BookingService bookingService;
    private final AuthenticatedUserContext authenticatedUserContext;

    public AdminBookingController(BookingService bookingService, AuthenticatedUserContext authenticatedUserContext) {
        this.bookingService = bookingService;
        this.authenticatedUserContext = authenticatedUserContext;
    }

    @GetMapping("/{eventId}/bookings")
    public ApiResponse<AdminEventBookingsResponse> getEventBookings(
            @PathVariable String eventId,
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "Page must not be negative") int page,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "Size must be at least 1") @Max(value = 50, message = "Size must not exceed 50") int size,
            HttpServletRequest servletRequest
    ) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "bookedAt"));
        return ApiResponse.success(
                "Event bookings fetched successfully",
                bookingService.getAdminEventBookings(
                        eventId,
                        currentUser(servletRequest),
                        servletRequest.getHeader(HttpHeaders.AUTHORIZATION),
                        pageable
                )
        );
    }

    private AuthValidationResponse currentUser(HttpServletRequest servletRequest) {
        return authenticatedUserContext.currentUser(servletRequest);
    }
}
