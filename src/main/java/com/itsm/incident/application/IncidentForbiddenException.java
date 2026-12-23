package com.itsm.incident.application;

public class IncidentForbiddenException extends RuntimeException {

    public IncidentForbiddenException(String message) {
        super(message);
    }
}
