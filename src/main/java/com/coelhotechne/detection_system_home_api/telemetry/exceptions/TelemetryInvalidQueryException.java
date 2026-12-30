package com.coelhotechne.detection_system_home_api.telemetry.exceptions;

public class TelemetryInvalidQueryException extends RuntimeException {
    public TelemetryInvalidQueryException(String message) {
        super(message);
    }
}
