package com.eventbooking.bookingservice.service;

import com.eventbooking.bookingservice.client.EventServiceClient;
import com.eventbooking.bookingservice.client.UserServiceClient;
import com.eventbooking.bookingservice.client.dto.AuthValidationResponse;
import com.eventbooking.bookingservice.client.dto.EventResponse;
import com.eventbooking.bookingservice.client.dto.UserSummaryResponse;
import com.eventbooking.bookingservice.dto.AdminEventBookingsResponse;
import com.eventbooking.bookingservice.dto.BookingResponse;
import com.eventbooking.bookingservice.dto.CreateBookingRequest;
import com.eventbooking.bookingservice.dto.EventBookingCancellationResponse;
import com.eventbooking.bookingservice.dto.PageResponse;
import com.eventbooking.bookingservice.exception.BadRequestException;
import com.eventbooking.bookingservice.exception.BookingConflictException;
import com.eventbooking.bookingservice.exception.ForbiddenException;
import com.eventbooking.bookingservice.model.Booking;
import com.eventbooking.bookingservice.model.BookingStatus;
import com.eventbooking.bookingservice.repository.BookingRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.anyList;

@ExtendWith(MockitoExtension.class)
class BookingServiceImplTest {

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private EventServiceClient eventServiceClient;

    @Mock
    private UserServiceClient userServiceClient;

    @InjectMocks
    private BookingServiceImpl bookingService;

    @Test
    void getBookingsByUserReturnsPagedBookingsForAuthenticatedUser() {
        AuthValidationResponse user = new AuthValidationResponse(true, "user-1", "user@example.com", "USER");
        PageRequest pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "bookedAt"));
        Booking booking = booking();

        when(bookingRepository.findByUserId("user-1", pageable))
                .thenReturn(new PageImpl<>(List.of(booking), pageable, 1));

        PageResponse<BookingResponse> response = bookingService.getBookingsByUser(user, pageable);

        assertThat(response.content()).hasSize(1);
        assertThat(response.content().getFirst().id()).isEqualTo("booking-1");
        assertThat(response.content().getFirst().userId()).isEqualTo("user-1");
        assertThat(response.content().getFirst().seatCount()).isEqualTo(1);
        assertThat(response.page()).isZero();
        assertThat(response.totalElements()).isEqualTo(1);
        assertThat(response.last()).isTrue();
        verify(bookingRepository).findByUserId("user-1", pageable);
    }

    @Test
    void getAdminEventBookingsReturnsPagedBookingsWithUserDetails() {
        AuthValidationResponse admin = new AuthValidationResponse(true, "admin-1", "admin@example.com", "ADMIN");
        PageRequest pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.DESC, "bookedAt"));
        Booking booking = booking();

        when(eventServiceClient.getEvent("event-1", "Bearer token")).thenReturn(eventResponse());
        when(bookingRepository.findByEventId("event-1", pageable))
                .thenReturn(new PageImpl<>(List.of(booking), pageable, 1));
        when(userServiceClient.getUsersByIds(List.of("user-1"), "Bearer token"))
                .thenReturn(List.of(new UserSummaryResponse("user-1", "Rushikesh", "rushi@test.com", "USER")));

        AdminEventBookingsResponse response = bookingService.getAdminEventBookings("event-1", admin, "Bearer token", pageable);

        assertThat(response.eventId()).isEqualTo("event-1");
        assertThat(response.eventTitle()).isEqualTo("Spring Summit");
        assertThat(response.totalBookings()).isEqualTo(1);
        assertThat(response.bookings()).hasSize(1);
        assertThat(response.bookings().getFirst().userName()).isEqualTo("Rushikesh");
        assertThat(response.bookings().getFirst().userEmail()).isEqualTo("rushi@test.com");
        verify(eventServiceClient).getEvent("event-1", "Bearer token");
        verify(bookingRepository).findByEventId("event-1", pageable);
    }

    @Test
    void getAdminEventBookingsRejectsNormalUser() {
        AuthValidationResponse user = new AuthValidationResponse(true, "user-1", "user@example.com", "USER");
        PageRequest pageable = PageRequest.of(0, 10);

        assertThatThrownBy(() -> bookingService.getAdminEventBookings("event-1", user, "Bearer token", pageable))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("Only ADMIN can view event bookings");

        verify(eventServiceClient, never()).getEvent("event-1", "Bearer token");
        verify(bookingRepository, never()).findByEventId("event-1", pageable);
    }

    @Test
    void createBookingReservesRequestedTicketsAndSavesTicketCount() {
        AuthValidationResponse user = new AuthValidationResponse(true, "user-1", "user@example.com", "USER");
        EventResponse event = eventResponse();

        when(eventServiceClient.getEvent("event-1", "Bearer token")).thenReturn(event);
        when(bookingRepository.sumConfirmedSeatCountByUserIdAndEventId("user-1", "event-1")).thenReturn(2);
        when(eventServiceClient.reserveSeats("event-1", 3, "Bearer token")).thenReturn(event);
        when(bookingRepository.save(org.mockito.ArgumentMatchers.any(Booking.class)))
                .thenAnswer(invocation -> {
                    Booking saved = invocation.getArgument(0);
                    saved.setId("booking-2");
                    saved.setBookedAt(Instant.parse("2026-05-23T11:00:00Z"));
                    return saved;
                });

        BookingResponse response = bookingService.createBooking(new CreateBookingRequest("event-1", 3), user, "Bearer token");

        assertThat(response.seatCount()).isEqualTo(3);
        assertThat(response.status()).isEqualTo(BookingStatus.CONFIRMED);
        verify(bookingRepository).save(org.mockito.ArgumentMatchers.argThat(booking ->
                "user-1".equals(booking.getCreatedBy()) && "user-1".equals(booking.getUpdatedBy())
        ));
        verify(eventServiceClient).reserveSeats("event-1", 3, "Bearer token");
    }

    @Test
    void createBookingRejectsLimitExceeded() {
        AuthValidationResponse user = new AuthValidationResponse(true, "user-1", "user@example.com", "USER");

        when(eventServiceClient.getEvent("event-1", "Bearer token")).thenReturn(eventResponse());
        when(bookingRepository.sumConfirmedSeatCountByUserIdAndEventId("user-1", "event-1")).thenReturn(4);

        assertThatThrownBy(() -> bookingService.createBooking(new CreateBookingRequest("event-1", 2), user, "Bearer token"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Booking limit exceeded. Maximum 5 tickets per event are allowed");

        verify(eventServiceClient, never()).reserveSeats("event-1", 2, "Bearer token");
    }

    @Test
    void createBookingRejectsInactiveEvent() {
        AuthValidationResponse user = new AuthValidationResponse(true, "user-1", "user@example.com", "USER");
        EventResponse inactiveEvent = new EventResponse(
                "event-1",
                "Spring Summit",
                "Spring Boot event",
                "Bengaluru",
                LocalDateTime.of(2026, 8, 12, 10, 0),
                "INACTIVE",
                50,
                50
        );

        when(eventServiceClient.getEvent("event-1", "Bearer token")).thenReturn(inactiveEvent);

        assertThatThrownBy(() -> bookingService.createBooking(new CreateBookingRequest("event-1", 1), user, "Bearer token"))
                .isInstanceOf(BadRequestException.class)
                .hasMessage("Event is not active");

        verify(eventServiceClient, never()).reserveSeats("event-1", 1, "Bearer token");
    }

    @Test
    void cancelBookingReleasesSeatAndMarksBookingCancelled() {
        AuthValidationResponse user = new AuthValidationResponse(true, "user-1", "user@example.com", "USER");
        Booking booking = booking();
        EventResponse releasedEvent = eventResponse();

        when(bookingRepository.findById("booking-1")).thenReturn(Optional.of(booking));
        when(eventServiceClient.releaseSeats("event-1", 1, "Bearer token")).thenReturn(releasedEvent);
        when(bookingRepository.save(booking)).thenReturn(booking);

        BookingResponse response = bookingService.cancelBooking("booking-1", user, "Bearer token");

        assertThat(response.status()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(response.seatCount()).isEqualTo(1);
        assertThat(booking.getUpdatedBy()).isEqualTo("user-1");
        verify(eventServiceClient).releaseSeats("event-1", 1, "Bearer token");
        verify(bookingRepository).save(booking);
    }

    @Test
    void cancelBookingRejectsAnotherUsersBooking() {
        AuthValidationResponse user = new AuthValidationResponse(true, "other-user", "other@example.com", "USER");
        Booking booking = booking();

        when(bookingRepository.findById("booking-1")).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> bookingService.cancelBooking("booking-1", user, "Bearer token"))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("You can cancel only your own booking");

        verify(eventServiceClient, never()).releaseSeats("event-1", 1, "Bearer token");
        verify(bookingRepository, never()).save(booking);
    }

    @Test
    void cancelBookingRejectsAlreadyCancelledBooking() {
        AuthValidationResponse user = new AuthValidationResponse(true, "user-1", "user@example.com", "USER");
        Booking booking = booking();
        booking.setStatus(BookingStatus.CANCELLED);

        when(bookingRepository.findById("booking-1")).thenReturn(Optional.of(booking));

        assertThatThrownBy(() -> bookingService.cancelBooking("booking-1", user, "Bearer token"))
                .isInstanceOf(BookingConflictException.class)
                .hasMessage("Booking is already cancelled");

        verify(eventServiceClient, never()).releaseSeats("event-1", 1, "Bearer token");
        verify(bookingRepository, never()).save(booking);
    }

    @Test
    void cancelConfirmedBookingsForEventCancelsOnlyConfirmedBookings() {
        AuthValidationResponse admin = new AuthValidationResponse(true, "admin-1", "admin@example.com", "ADMIN");
        Booking booking = booking();

        when(bookingRepository.findByEventIdAndStatus("event-1", BookingStatus.CONFIRMED))
                .thenReturn(List.of(booking));

        EventBookingCancellationResponse response = bookingService.cancelConfirmedBookingsForEvent("event-1", admin);

        assertThat(response.eventId()).isEqualTo("event-1");
        assertThat(response.cancelledBookings()).isEqualTo(1);
        assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
        assertThat(booking.getUpdatedBy()).isEqualTo("admin-1");
        verify(bookingRepository).saveAll(List.of(booking));
    }

    @Test
    void cancelConfirmedBookingsForEventRejectsNormalUser() {
        AuthValidationResponse user = new AuthValidationResponse(true, "user-1", "user@example.com", "USER");

        assertThatThrownBy(() -> bookingService.cancelConfirmedBookingsForEvent("event-1", user))
                .isInstanceOf(ForbiddenException.class)
                .hasMessage("Only ADMIN can cancel event bookings");

        verify(bookingRepository, never()).findByEventIdAndStatus("event-1", BookingStatus.CONFIRMED);
        verify(bookingRepository, never()).saveAll(anyList());
    }

    private Booking booking() {
        Booking booking = new Booking();
        booking.setId("booking-1");
        booking.setUserId("user-1");
        booking.setUserEmail("user@example.com");
        booking.setEventId("event-1");
        booking.setEventTitle("Spring Summit");
        booking.setEventDate(LocalDateTime.of(2026, 8, 12, 10, 0));
        booking.setSeatCount(1);
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setBookedAt(Instant.parse("2026-05-23T10:00:00Z"));
        return booking;
    }

    private EventResponse eventResponse() {
        return new EventResponse(
                "event-1",
                "Spring Summit",
                "Spring Boot event",
                "Bengaluru",
                LocalDateTime.of(2026, 8, 12, 10, 0),
                "ACTIVE",
                50,
                50
        );
    }
}
