package com.itsm.incident.application;

public class IncidentValidationException extends RuntimeException {

    public IncidentValidationException(String message) {
        super(message);
    }
}
