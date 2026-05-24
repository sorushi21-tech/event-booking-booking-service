package com.eventbooking.bookingservice.service;

import com.eventbooking.bookingservice.client.EventServiceClient;
import com.eventbooking.bookingservice.client.UserServiceClient;
import com.eventbooking.bookingservice.client.dto.AuthValidationResponse;
import com.eventbooking.bookingservice.client.dto.EventResponse;
import com.eventbooking.bookingservice.client.dto.UserSummaryResponse;
import com.eventbooking.bookingservice.dto.AdminBookingItemResponse;
import com.eventbooking.bookingservice.dto.AdminEventBookingsResponse;
import com.eventbooking.bookingservice.dto.BookingResponse;
import com.eventbooking.bookingservice.dto.CreateBookingRequest;
import com.eventbooking.bookingservice.dto.EventBookingCancellationResponse;
import com.eventbooking.bookingservice.dto.PageResponse;
import com.eventbooking.bookingservice.exception.BadRequestException;
import com.eventbooking.bookingservice.exception.BookingConflictException;
import com.eventbooking.bookingservice.exception.DownstreamServiceException;
import com.eventbooking.bookingservice.exception.ForbiddenException;
import com.eventbooking.bookingservice.exception.ResourceNotFoundException;
import com.eventbooking.bookingservice.model.Booking;
import com.eventbooking.bookingservice.model.BookingStatus;
import com.eventbooking.bookingservice.repository.BookingRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.List;

@Service
public class BookingServiceImpl implements BookingService {

    private static final int MAX_TICKETS_PER_USER_PER_EVENT = 5;

    private static final Logger log = LoggerFactory.getLogger(BookingServiceImpl.class);

    private final BookingRepository bookingRepository;
    private final EventServiceClient eventServiceClient;
    private final UserServiceClient userServiceClient;

    public BookingServiceImpl(
            BookingRepository bookingRepository,
            EventServiceClient eventServiceClient,
            UserServiceClient userServiceClient
    ) {
        this.bookingRepository = bookingRepository;
        this.eventServiceClient = eventServiceClient;
        this.userServiceClient = userServiceClient;
    }

    @Override
    public BookingResponse createBooking(CreateBookingRequest request, AuthValidationResponse user, String authorizationHeader) {
        int requestedTickets = request.ticketCount();
        log.info("Booking creation requested userId={} email={} eventId={} ticketCount={}", user.userId(), user.email(), request.eventId(), requestedTickets);
        EventResponse event = eventServiceClient.getEvent(request.eventId(), authorizationHeader);

        if (!"ACTIVE".equals(event.status())) {
            throw new BadRequestException("Event is not active");
        }

        if (event.availableSeats() == null || event.availableSeats() < requestedTickets) {
            throw new BadRequestException("Not enough seats available");
        }

        int existingTickets = confirmedTicketCount(user.userId(), request.eventId());
        if (existingTickets + requestedTickets > MAX_TICKETS_PER_USER_PER_EVENT) {
            throw new BadRequestException("Booking limit exceeded. Maximum 5 tickets per event are allowed");
        }

        EventResponse reservedEvent = eventServiceClient.reserveSeats(request.eventId(), requestedTickets, authorizationHeader);

        Booking booking = new Booking();
        booking.setUserId(user.userId());
        booking.setUserEmail(user.email());
        booking.setEventId(reservedEvent.id());
        booking.setEventTitle(reservedEvent.title());
        booking.setEventDate(reservedEvent.eventDate());
        booking.setSeatCount(requestedTickets);
        booking.setStatus(BookingStatus.CONFIRMED);
        booking.setCreatedBy(user.userId());
        booking.setUpdatedBy(user.userId());

        Booking savedBooking = bookingRepository.save(booking);
        log.info("Booking created successfully bookingId={} userId={} eventId={}", savedBooking.getId(), savedBooking.getUserId(), savedBooking.getEventId());
        return toResponse(savedBooking);
    }

    private int confirmedTicketCount(String userId, String eventId) {
        Integer count = bookingRepository.sumConfirmedSeatCountByUserIdAndEventId(userId, eventId);
        return count == null ? 0 : count;
    }

    @Override
    public PageResponse<BookingResponse> getBookingsByUser(AuthValidationResponse user, Pageable pageable) {
        log.debug("Fetching booking history userId={} page={} size={}", user.userId(), pageable.getPageNumber(), pageable.getPageSize());
        Page<BookingResponse> bookings = bookingRepository.findByUserId(user.userId(), pageable)
                .map(this::toResponse);
        return PageResponse.from(bookings);
    }

    @Override
    public AdminEventBookingsResponse getAdminEventBookings(
            String eventId,
            AuthValidationResponse user,
            String authorizationHeader,
            Pageable pageable
    ) {
        if (!"ADMIN".equals(String.valueOf(user.role()))) {
            log.warn("Admin booking list forbidden userId={} role={} eventId={}", user.userId(), user.role(), eventId);
            throw new ForbiddenException("Only ADMIN can view event bookings");
        }

        log.info("Admin booking list requested adminUserId={} eventId={} page={} size={}", user.userId(), eventId, pageable.getPageNumber(), pageable.getPageSize());
        EventResponse event = eventServiceClient.getEvent(eventId, authorizationHeader);
        Page<Booking> bookings = bookingRepository.findByEventId(eventId, pageable);

        Map<String, UserSummaryResponse> usersById = getUsersById(bookings, authorizationHeader);
        var bookingItems = bookings.getContent().stream()
                .map(booking -> toAdminBookingItem(booking, usersById.get(booking.getUserId())))
                .toList();

        log.info("Admin booking list loaded adminUserId={} eventId={} count={} total={}", user.userId(), eventId, bookingItems.size(), bookings.getTotalElements());
        return new AdminEventBookingsResponse(
                event.id(),
                event.title(),
                bookings.getTotalElements(),
                bookings.getNumber(),
                bookings.getSize(),
                bookingItems,
                bookings.getTotalPages(),
                bookings.isFirst(),
                bookings.isLast()
        );
    }

    @Override
    public BookingResponse cancelBooking(String bookingId, AuthValidationResponse user, String authorizationHeader) {
        log.info("Booking cancellation requested bookingId={} userId={}", bookingId, user.userId());

        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResourceNotFoundException("Booking not found"));

        if (!booking.getUserId().equals(user.userId())) {
            throw new ForbiddenException("You can cancel only your own booking");
        }

        if (booking.getStatus() == BookingStatus.CANCELLED) {
            throw new BookingConflictException("Booking is already cancelled");
        }

        if (booking.getStatus() != BookingStatus.CONFIRMED) {
            throw new BookingConflictException("Only confirmed bookings can be cancelled");
        }

        eventServiceClient.releaseSeats(booking.getEventId(), booking.getSeatCount(), authorizationHeader);

        booking.setStatus(BookingStatus.CANCELLED);
        booking.setUpdatedBy(user.userId());
        Booking savedBooking = bookingRepository.save(booking);
        log.info("Booking cancelled successfully bookingId={} userId={} eventId={}", savedBooking.getId(), savedBooking.getUserId(), savedBooking.getEventId());
        return toResponse(savedBooking);
    }

    @Override
    public EventBookingCancellationResponse cancelConfirmedBookingsForEvent(String eventId, AuthValidationResponse user) {
        if (!"ADMIN".equals(String.valueOf(user.role()))) {
            log.warn("Internal event booking cancellation forbidden userId={} role={} eventId={}", user.userId(), user.role(), eventId);
            throw new ForbiddenException("Only ADMIN can cancel event bookings");
        }

        log.info("Internal event booking cancellation requested adminUserId={} eventId={}", user.userId(), eventId);
        List<Booking> confirmedBookings = bookingRepository.findByEventIdAndStatus(eventId, BookingStatus.CONFIRMED);
        confirmedBookings.forEach(booking -> {
            booking.setStatus(BookingStatus.CANCELLED);
            booking.setUpdatedBy(user.userId());
        });

        if (!confirmedBookings.isEmpty()) {
            bookingRepository.saveAll(confirmedBookings);
        }

        log.info("Internal event booking cancellation completed adminUserId={} eventId={} cancelledBookings={}", user.userId(), eventId, confirmedBookings.size());
        return new EventBookingCancellationResponse(eventId, confirmedBookings.size());
    }

    private BookingResponse toResponse(Booking booking) {
        return new BookingResponse(
                booking.getId(),
                booking.getUserId(),
                booking.getUserEmail(),
                booking.getEventId(),
                booking.getEventTitle(),
                booking.getEventDate(),
                booking.getSeatCount(),
                booking.getStatus(),
                booking.getBookedAt()
        );
    }

    private Map<String, UserSummaryResponse> getUsersById(Page<Booking> bookings, String authorizationHeader) {
        var userIds = bookings.getContent().stream()
                .map(Booking::getUserId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        try {
            return userServiceClient.getUsersByIds(userIds, authorizationHeader).stream()
                    .collect(Collectors.toMap(UserSummaryResponse::userId, Function.identity()));
        } catch (DownstreamServiceException ex) {
            log.warn("User detail enrichment skipped reason={}", ex.getMessage());
            return Map.of();
        }
    }

    private AdminBookingItemResponse toAdminBookingItem(Booking booking, UserSummaryResponse user) {
        String userName = user == null || user.name() == null ? "Unknown user" : user.name();
        String userEmail = user == null || user.email() == null ? booking.getUserEmail() : user.email();

        return new AdminBookingItemResponse(
                booking.getId(),
                booking.getUserId(),
                userName,
                userEmail,
                booking.getSeatCount(),
                booking.getStatus(),
                booking.getBookedAt()
        );
    }
}
