package com.coelhotechne.detection_system_home_api.globalClass.exceptions;

public class DomainInvariantViolationException extends RuntimeException{
    public DomainInvariantViolationException(String message) {
        super(message);
    }
}
