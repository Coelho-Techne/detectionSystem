package com.coelhotechne.detection_system_home_api.watchActuator.api.dto.link;

import com.coelhotechne.detection_system_home_api.watchActuator.domain.WatchEvent;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchEventType;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.Instant;
import java.util.UUID;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record WatchEventResponse(
        UUID eventId,
        WatchEventType eventType,
        Instant occurredAt,
        Instant receivedAt,
        String message,
        Double latitude,
        Double longitude,
        Integer heartRateBpm,
        UUID audioClipId
) {
    public static WatchEventResponse of(WatchEvent event){
        return new WatchEventResponse(
                event.getEventId(),
                event.getEventType(),
                event.getOccurredAt(),
                event.getReceivedAt(),
                event.getMessage(),
                event.getLatitude(),
                event.getLongitude(),
                event.getHeartRateBpm(),
                event.getAudioClipId()
        );
    }
}
