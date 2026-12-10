package com.coelhotechne.detection_system.watchActuator.event;

import com.coelhotechne.detection_system.watchActuator.domain.enums.WatchEventType;

import java.time.Instant;
import java.util.UUID;

public record WatchEventRecorded(
        UUID watchId,
        String watchName,
        UUID zoneId,
        WatchEventType eventType,
        String message,
        Instant occurredAt
) {
}
