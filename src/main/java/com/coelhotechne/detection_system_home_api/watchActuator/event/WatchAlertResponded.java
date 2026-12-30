package com.coelhotechne.detection_system_home_api.watchActuator.event;

import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchAlertResponseAction;

import java.time.Instant;
import java.util.UUID;

public record WatchAlertResponded(
        UUID watchId,
        String watchName,
        UUID wearerUserId,
        UUID alertId,
        WatchAlertResponseAction action,
        String note,
        UUID audioClipId,
        Instant respondedAt
) {
}
