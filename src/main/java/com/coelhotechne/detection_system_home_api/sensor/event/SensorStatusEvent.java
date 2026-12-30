package com.coelhotechne.detection_system_home_api.sensor.event;

import com.coelhotechne.detection_system_home_api.sensor.domain.enums.SensorStatus;

import java.time.Instant;
import java.util.UUID;

public record SensorStatusEvent (
        UUID eventId,
        UUID sensorId,
        SensorStatus previousStatus,
        SensorStatus newStatus,
        Instant occurredAt
)implements SensorEvent{
}
