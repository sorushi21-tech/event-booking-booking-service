package com.eventbooking.bookingservice.auth;

import com.eventbooking.bookingservice.client.dto.AuthValidationResponse;
import com.eventbooking.bookingservice.exception.UnauthorizedException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

@Component
public class AuthenticatedUserContext {

    public AuthValidationResponse currentUser(HttpServletRequest request) {
        Object user = request.getAttribute(CentralAuthFilter.AUTHENTICATED_USER_ATTRIBUTE);
        if (user instanceof AuthValidationResponse authenticatedUser) {
            return authenticatedUser;
        }
        throw new UnauthorizedException("Authenticated user was not found in request context");
    }
}
