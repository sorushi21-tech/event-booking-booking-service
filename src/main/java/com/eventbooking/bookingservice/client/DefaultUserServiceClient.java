package com.eventbooking.bookingservice.client;

import com.eventbooking.bookingservice.client.dto.AuthValidationResponse;
import com.eventbooking.bookingservice.client.dto.UserBatchRequest;
import com.eventbooking.bookingservice.client.dto.UserSummaryResponse;
import com.eventbooking.bookingservice.client.exception.ClientServiceUnavailableException;
import com.eventbooking.bookingservice.client.exception.ClientUnauthorizedException;
import com.eventbooking.bookingservice.dto.ApiResponse;
import com.eventbooking.bookingservice.exception.DownstreamServiceException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;

@Component
public class DefaultUserServiceClient implements UserServiceClient {

    private final WebClient userServiceWebClient;
    private final Duration timeout;

    public DefaultUserServiceClient(
            @Qualifier("userServiceWebClient") WebClient userServiceWebClient,
            @Value("${app.event-booking-user-service.timeout}") Duration timeout
    ) {
        this.userServiceWebClient = userServiceWebClient;
        this.timeout = timeout;
    }

    @Override
    public AuthValidationResponse validateToken(String authorizationHeader) {
        try {
            return userServiceWebClient.post()
                    .uri("/auth/validate")
                    .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                    .retrieve()
                    .onStatus(HttpStatusCode::is4xxClientError, response ->
                            Mono.error(new ClientUnauthorizedException("Invalid or expired token")))
                    .onStatus(HttpStatusCode::is5xxServerError, response ->
                            Mono.error(new ClientServiceUnavailableException("Authentication service unavailable")))
                    .bodyToMono(new ParameterizedTypeReference<ApiResponse<AuthValidationResponse>>() {
                    })
                    .map(ApiResponse::data)
                    .timeout(timeout)
                    .block();
        } catch (ClientUnauthorizedException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ClientServiceUnavailableException("Authentication service unavailable", ex);
        }
    }

    @Override
    public List<UserSummaryResponse> getUsersByIds(List<String> userIds, String authorizationHeader) {
        if (userIds == null || userIds.isEmpty()) {
            return List.of();
        }

        try {
            return userServiceWebClient.post()
                    .uri("/internal/users/batch")
                    .header(HttpHeaders.AUTHORIZATION, authorizationHeader)
                    .bodyValue(new UserBatchRequest(userIds))
                    .retrieve()
                    .onStatus(HttpStatusCode::is4xxClientError, response ->
                            Mono.error(new DownstreamServiceException("Unable to fetch user details")))
                    .onStatus(HttpStatusCode::is5xxServerError, response ->
                            Mono.error(new DownstreamServiceException("User service unavailable")))
                    .bodyToMono(new ParameterizedTypeReference<ApiResponse<List<UserSummaryResponse>>>() {
                    })
                    .map(ApiResponse::data)
                    .timeout(timeout)
                    .blockOptional()
                    .orElse(List.of());
        } catch (ClientUnauthorizedException ex) {
            throw ex;
        } catch (ClientServiceUnavailableException | DownstreamServiceException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new DownstreamServiceException("User service is unavailable");
        }
    }
}
