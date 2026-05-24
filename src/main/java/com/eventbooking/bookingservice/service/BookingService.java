package com.eventbooking.bookingservice.service;

import com.eventbooking.bookingservice.client.dto.AuthValidationResponse;
import com.eventbooking.bookingservice.dto.AdminEventBookingsResponse;
import com.eventbooking.bookingservice.dto.BookingResponse;
import com.eventbooking.bookingservice.dto.CreateBookingRequest;
import com.eventbooking.bookingservice.dto.EventBookingCancellationResponse;
import com.eventbooking.bookingservice.dto.PageResponse;
import org.springframework.data.domain.Pageable;

public interface BookingService {

    BookingResponse createBooking(CreateBookingRequest request, AuthValidationResponse user, String authorizationHeader);

    PageResponse<BookingResponse> getBookingsByUser(AuthValidationResponse user, Pageable pageable);

    AdminEventBookingsResponse getAdminEventBookings(String eventId, AuthValidationResponse user, String authorizationHeader, Pageable pageable);

    BookingResponse cancelBooking(String bookingId, AuthValidationResponse user, String authorizationHeader);

    EventBookingCancellationResponse cancelConfirmedBookingsForEvent(String eventId, AuthValidationResponse user);
}
