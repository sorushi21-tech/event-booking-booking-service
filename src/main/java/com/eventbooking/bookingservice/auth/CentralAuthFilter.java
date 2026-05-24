package com.eventbooking.bookingservice.auth;

import com.eventbooking.bookingservice.client.UserServiceClient;
import com.eventbooking.bookingservice.client.dto.AuthValidationResponse;
import com.eventbooking.bookingservice.client.exception.ClientServiceUnavailableException;
import com.eventbooking.bookingservice.client.exception.ClientUnauthorizedException;
import com.eventbooking.bookingservice.dto.ErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class CentralAuthFilter extends OncePerRequestFilter {

    public static final String AUTHENTICATED_USER_ATTRIBUTE = "authenticatedUser";
    public static final String AUTHENTICATED_USER_ID_ATTRIBUTE = "authenticatedUserId";
    public static final String AUTHENTICATED_USER_EMAIL_ATTRIBUTE = "authenticatedUserEmail";
    public static final String AUTHENTICATED_USER_ROLE_ATTRIBUTE = "authenticatedUserRole";

    private static final Logger log = LoggerFactory.getLogger(CentralAuthFilter.class);

    private final UserServiceClient userServiceClient;
    private final ObjectMapper objectMapper;

    public CentralAuthFilter(UserServiceClient userServiceClient, ObjectMapper objectMapper) {
        this.userServiceClient = userServiceClient;
        this.objectMapper = objectMapper;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return "OPTIONS".equalsIgnoreCase(request.getMethod());
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String authorizationHeader = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (authorizationHeader == null || !authorizationHeader.startsWith("Bearer ")) {
            log.warn("Unauthorized access attempt path={} reason=missing_bearer_token", request.getRequestURI());
            writeError(response, HttpStatus.UNAUTHORIZED, "Missing bearer token");
            return;
        }

        try {
            AuthValidationResponse authenticatedUser = userServiceClient.validateToken(authorizationHeader);
            if (authenticatedUser == null || !authenticatedUser.valid()) {
                log.warn("Unauthorized access attempt path={} reason=invalid_token", request.getRequestURI());
                writeError(response, HttpStatus.UNAUTHORIZED, "Invalid token");
                return;
            }

            request.setAttribute(AUTHENTICATED_USER_ATTRIBUTE, authenticatedUser);
            request.setAttribute(AUTHENTICATED_USER_ID_ATTRIBUTE, authenticatedUser.userId());
            request.setAttribute(AUTHENTICATED_USER_EMAIL_ATTRIBUTE, authenticatedUser.email());
            request.setAttribute(AUTHENTICATED_USER_ROLE_ATTRIBUTE, authenticatedUser.role());
            log.info("Central auth validation successful userId={} email={} role={} path={}", authenticatedUser.userId(), authenticatedUser.email(), authenticatedUser.role(), request.getRequestURI());
            filterChain.doFilter(request, response);
        } catch (ClientUnauthorizedException ex) {
            log.warn("Central auth validation failed path={} message={}", request.getRequestURI(), ex.getMessage());
            writeError(response, HttpStatus.UNAUTHORIZED, "Invalid or expired token");
        } catch (ClientServiceUnavailableException ex) {
            log.error("Central auth validation unavailable path={} message={}", request.getRequestURI(), ex.getMessage(), ex);
            writeError(response, HttpStatus.SERVICE_UNAVAILABLE, "Authentication service unavailable");
        }
    }

    private void writeError(HttpServletResponse response, HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getOutputStream(), ErrorResponse.of(message, java.util.List.of()));
    }
}
