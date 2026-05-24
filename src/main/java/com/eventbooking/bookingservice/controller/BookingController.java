package com.eventbooking.bookingservice.controller;

import com.eventbooking.bookingservice.auth.AuthenticatedUserContext;
import com.eventbooking.bookingservice.client.dto.AuthValidationResponse;
import com.eventbooking.bookingservice.dto.ApiResponse;
import com.eventbooking.bookingservice.dto.BookingResponse;
import com.eventbooking.bookingservice.dto.CreateBookingRequest;
import com.eventbooking.bookingservice.dto.PageResponse;
import com.eventbooking.bookingservice.service.BookingService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/bookings")
@Validated
public class BookingController {

    private final BookingService bookingService;
    private final AuthenticatedUserContext authenticatedUserContext;

    public BookingController(BookingService bookingService, AuthenticatedUserContext authenticatedUserContext) {
        this.bookingService = bookingService;
        this.authenticatedUserContext = authenticatedUserContext;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<BookingResponse> createBooking(@Valid @RequestBody CreateBookingRequest request, HttpServletRequest servletRequest) {
        return ApiResponse.success(
                "Booking created successfully",
                bookingService.createBooking(request, currentUser(servletRequest), servletRequest.getHeader(HttpHeaders.AUTHORIZATION))
        );
    }

    @GetMapping("/my")
    public ApiResponse<PageResponse<BookingResponse>> myBookings(
            @RequestParam(defaultValue = "0") @Min(value = 0, message = "Page must not be negative") int page,
            @RequestParam(defaultValue = "10") @Min(value = 1, message = "Size must be at least 1") @Max(value = 50, message = "Size must not exceed 50") int size,
            HttpServletRequest servletRequest
    ) {
        PageRequest pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "bookedAt"));
        return ApiResponse.success("Bookings fetched successfully", bookingService.getBookingsByUser(currentUser(servletRequest), pageable));
    }

    @DeleteMapping("/{bookingId}")
    public ApiResponse<BookingResponse> cancelBooking(@PathVariable String bookingId, HttpServletRequest servletRequest) {
        return ApiResponse.success(
                "Booking cancelled successfully",
                bookingService.cancelBooking(
                        bookingId,
                        currentUser(servletRequest),
                        servletRequest.getHeader(HttpHeaders.AUTHORIZATION)
                )
        );
    }

    private AuthValidationResponse currentUser(HttpServletRequest servletRequest) {
        return authenticatedUserContext.currentUser(servletRequest);
    }
}
