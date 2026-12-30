package com.coelhotechne.detection_system_home_api.watchActuator.event;

import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchAudioDirection;

import java.time.Instant;
import java.util.UUID;

public record WatchAudioStored(
        UUID clipId,
        UUID watchId,
        WatchAudioDirection direction,
        UUID alertId,
        String contentType,
        long sizeBytes,
        Integer durationMs,
        String sha256,
        String label,
        String createdBy,
        Instant createdAt
) {
}
