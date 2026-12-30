package com.coelhotechne.detection_system_home_api.watchActuator.event;

import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchEventType;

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
