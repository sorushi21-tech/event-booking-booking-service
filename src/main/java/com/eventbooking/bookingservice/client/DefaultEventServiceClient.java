package com.eventbooking.bookingservice.client;

import com.eventbooking.bookingservice.client.dto.ClientErrorResponse;
import com.eventbooking.bookingservice.client.dto.EventResponse;
import com.eventbooking.bookingservice.client.dto.ReleaseSeatsRequest;
import com.eventbooking.bookingservice.client.dto.SeatRequest;
import com.eventbooking.bookingservice.dto.ApiResponse;
import com.eventbooking.bookingservice.exception.BadRequestException;
import com.eventbooking.bookingservice.exception.BookingConflictException;
import com.eventbooking.bookingservice.exception.DownstreamServiceException;
import com.eventbooking.bookingservice.exception.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;

@Component
public class DefaultEventServiceClient implements EventServiceClient {

    private final WebClient eventServiceWebClient;
    private final Duration timeout;

    public DefaultEventServiceClient(
            @Qualifier("eventServiceWebClient") WebClient eventServiceWebClient,
            @Value("${app.event-booking-event-service.timeout}") Duration timeout
    ) {
        this.eventServiceWebClient = eventServiceWebClient;
        this.timeout = timeout;
    }

    @Override
    public EventResponse getEvent(String eventId, String authorizationHeader) {
        return executeEventRequest(
                eventServiceWebClient.get()
                        .uri("/api/events/{id}", eventId)
                        .header(HttpHeaders.AUTHORIZATION, authorizationHeader),
                "Unable to verify event"
        );
    }

    @Override
    public EventResponse reserveSeat(String eventId, String authorizationHeader) {
        return reserveSeats(eventId, 1, authorizationHeader);
    }

    @Override
    public EventResponse reserveSeats(String eventId, int seatCount, String authorizationHeader) {
        return executeEventRequest(
                eventServiceWebClient.put()
                        .uri("/api/events/{id}/reserve-seats", eventId)
                        .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                        .bodyValue(new SeatRequest(seatCount)),
                "Unable to reserve event seat"
        );
    }

    @Override
    public EventResponse releaseSeats(String eventId, int seatCount, String authorizationHeader) {
        return executeEventRequest(
                eventServiceWebClient.put()
                        .uri("/api/events/{id}/release-seats", eventId)
                        .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                        .bodyValue(new ReleaseSeatsRequest(seatCount)),
                "Unable to release event seats"
        );
    }

    private EventResponse executeEventRequest(WebClient.RequestHeadersSpec<?> requestSpec, String failureMessage) {
        try {
            return requestSpec.retrieve()
                    .onStatus(status -> status == HttpStatus.NOT_FOUND, response ->
                            Mono.error(new ResourceNotFoundException("Event not found")))
                    .onStatus(status -> status == HttpStatus.CONFLICT, response ->
                            Mono.error(new BookingConflictException("No seats available for this event")))
                    .onStatus(status -> status == HttpStatus.BAD_REQUEST, response ->
                            response.bodyToMono(ClientErrorResponse.class)
                                    .map(ClientErrorResponse::message)
                                    .defaultIfEmpty("Invalid event request")
                                    .flatMap(message -> Mono.error(new BadRequestException(message))))
                    .onStatus(HttpStatusCode::isError, response ->
                            Mono.error(new DownstreamServiceException(failureMessage)))
                    .bodyToMono(new ParameterizedTypeReference<ApiResponse<EventResponse>>() {
                    })
                    .map(ApiResponse::data)
                    .timeout(timeout)
                    .block();
        } catch (ResourceNotFoundException | BookingConflictException | BadRequestException | DownstreamServiceException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new DownstreamServiceException("Event service is unavailable");
        }
    }

}
