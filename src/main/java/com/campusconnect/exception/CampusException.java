package com.campusconnect.exception;

import org.springframework.http.HttpStatus;

public class CampusException extends RuntimeException {
    private final HttpStatus status;

    public CampusException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus status() { return status; }

    public static CampusException invalid(String message) { return new CampusException(HttpStatus.BAD_REQUEST, message); }
    public static CampusException conflict(String message) { return new CampusException(HttpStatus.CONFLICT, message); }
    public static CampusException forbidden() { return new CampusException(HttpStatus.FORBIDDEN, "You do not have access to this action."); }
    public static CampusException missing(String subject) { return new CampusException(HttpStatus.NOT_FOUND, subject + " was not found."); }
}
