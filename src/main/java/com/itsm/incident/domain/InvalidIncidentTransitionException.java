package com.itsm.incident.domain;

public class InvalidIncidentTransitionException extends RuntimeException {

    public InvalidIncidentTransitionException(String message) {
        super(message);
    }
}
