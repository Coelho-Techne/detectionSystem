package com.coelhotechne.detection_system_home_api.watchActuator.api.dto.link;

import com.coelhotechne.detection_system_home_api.watchActuator.domain.WatchAudioClip;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchAudioDirection;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.Instant;
import java.util.UUID;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record WatchAudioResponse (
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
        Instant createdAt,
        Instant playedAt,
        Instant expiresAt
){
    public static WatchAudioResponse of(WatchAudioClip c){
        return new WatchAudioResponse(c.getUuid(),
                c.getWatchId(),
                c.getDirection(),
                c.getAlertId(),
                c.getFormat().getContentType(),
                c.getSizeBytes(),
                c.getDurationMs(),
                c.getSha256(),
                c.getLabel(),
                c.getCreatedBy(),
                c.getCreatedAt(),
                c.getPlayedAt(),
                c.getExpiresAt());
    }
}
