package com.eventbooking.bookingservice.client;

import com.eventbooking.bookingservice.client.dto.EventResponse;

public interface EventServiceClient {

    EventResponse getEvent(String eventId, String authorizationHeader);

    EventResponse reserveSeat(String eventId, String authorizationHeader);

    EventResponse reserveSeats(String eventId, int seatCount, String authorizationHeader);

    EventResponse releaseSeats(String eventId, int seatCount, String authorizationHeader);
}
