package com.homemate.homemate_api.auth;

import org.springframework.http.HttpStatus;

public class AuthInputException extends RuntimeException {
    private final HttpStatus status;
    public AuthInputException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }
    public HttpStatus status() { return status; }
}
