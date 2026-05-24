package com.eventbooking.bookingservice.repository;

import com.eventbooking.bookingservice.model.Booking;
import com.eventbooking.bookingservice.model.BookingStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.Aggregation;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface BookingRepository extends MongoRepository<Booking, String> {

    Page<Booking> findByUserId(String userId, Pageable pageable);

    Page<Booking> findByEventId(String eventId, Pageable pageable);

    List<Booking> findByEventIdAndStatus(String eventId, BookingStatus status);

    @Aggregation(pipeline = {
            "{ '$match': { 'userId': ?0, 'eventId': ?1, 'status': 'CONFIRMED' } }",
            "{ '$group': { '_id': null, 'total': { '$sum': { '$ifNull': [ '$seatCount', 1 ] } } } }"
    })
    Integer sumConfirmedSeatCountByUserIdAndEventId(String userId, String eventId);
}
