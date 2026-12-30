package com.coelhotechne.detection_system_home_api.sensor.event;

import com.coelhotechne.detection_system_home_api.sensor.domain.payload.SensorDetectionPayload;

import java.time.Instant;
import java.util.UUID;

public record SensorDetectionEvent(
        UUID eventId,
        UUID sensorId,
        SensorDetectionPayload detection,
        Instant occurredAt,
        Instant detectedAt
) implements SensorEvent {
}

