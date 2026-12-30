package com.coelhotechne.detection_system_home_api.watchActuator.api.dto.link;

import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchEventType;
import jakarta.validation.constraints.*;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.Instant;
import java.util.UUID;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record WatchEventItem(
        @NotNull
        UUID eventId,
        @NotNull
        WatchEventType type,
        @NotNull
        Instant occurredAt,
        @Size(max = 500)
        String message,
        @DecimalMin("-90.0") @DecimalMax("90.0")
        Double latitude,
        @DecimalMin("-180.0") @DecimalMax("180.0")
        Double longitude,
        @Min(0) @Max(260)
        Integer heartRateBpm,
        UUID audioClipId
) {
}
