package com.coelhotechne.detection_system_home_api.watchActuator.api.dto.link;

import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.Instant;
import java.util.UUID;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record WatchHeartbeatResponse(
        UUID watchId,
        Instant serverTime,
        Integer samplingIntervalMs,
        long pendingAlerts,
        long pendingAudio,
        boolean applied
) {
}
