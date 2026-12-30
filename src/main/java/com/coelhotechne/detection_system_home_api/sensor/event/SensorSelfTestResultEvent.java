package com.coelhotechne.detection_system_home_api.sensor.event;

import com.coelhotechne.detection_system_home_api.sensor.domain.homologation.SensorSelfTestOutcome;

import java.time.Instant;
import java.util.UUID;

public record SensorSelfTestResultEvent (
        UUID eventId,
        UUID sensorId,
        UUID requestId,
        SensorSelfTestOutcome outcome,
        Instant occurredAt
)implements SensorEvent {
}
