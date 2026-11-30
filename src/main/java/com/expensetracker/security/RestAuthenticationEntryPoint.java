package com.expensetracker.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * 401 Unauthorized = "I don't know who you are": no token, or an invalid/expired one.
 * (Compare with 403 Forbidden in {@link RestAccessDeniedHandler}.)
 */
@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        boolean badToken = authException instanceof InvalidBearerTokenException;
        // Standard header telling the client which kind of credentials to send.
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, badToken ? "Bearer error=\"invalid_token\"" : "Bearer");
        ProblemJsonWriter.write(request, response, HttpStatus.UNAUTHORIZED,
                badToken ? "Access token is invalid or expired" : "Authentication required");
    }
}
