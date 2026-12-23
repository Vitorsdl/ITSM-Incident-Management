package com.itsm.incident.domain;

public class InvalidIncidentRequestException extends RuntimeException {

    public InvalidIncidentRequestException(String message) {
        super(message);
    }
}
