package com.homemate.homemate_api.donhang;

import org.springframework.http.HttpStatus;

final class DonHangInputException extends RuntimeException {
    private final HttpStatus status;

    DonHangInputException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    HttpStatus status() { return status; }
}
