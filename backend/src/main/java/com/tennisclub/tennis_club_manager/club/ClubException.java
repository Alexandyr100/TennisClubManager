package com.tennisclub.tennis_club_manager.club;

import org.springframework.http.HttpStatus;

public class ClubException extends RuntimeException {

    private final HttpStatus status;

    public ClubException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public static ClubException badRequest(String message) {
        return new ClubException(HttpStatus.BAD_REQUEST, message);
    }

    public static ClubException forbidden(String message) {
        return new ClubException(HttpStatus.FORBIDDEN, message);
    }

    public static ClubException notFound(String message) {
        return new ClubException(HttpStatus.NOT_FOUND, message);
    }
}
