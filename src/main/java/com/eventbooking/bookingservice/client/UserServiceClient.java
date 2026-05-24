package com.eventbooking.bookingservice.client;

import com.eventbooking.bookingservice.client.dto.AuthValidationResponse;
import com.eventbooking.bookingservice.client.dto.UserSummaryResponse;

import java.util.List;

public interface UserServiceClient {

    AuthValidationResponse validateToken(String authorizationHeader);

    List<UserSummaryResponse> getUsersByIds(List<String> userIds, String authorizationHeader);
}
