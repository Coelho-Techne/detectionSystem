package com.coelhotechne.detection_system_home_api.telemetry.exceptions;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public class TelemetryRejectedException extends RuntimeException {
    public TelemetryRejectedException(@NotNull UUID uuid, String message) {
        super(message);
    }
}
