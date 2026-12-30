package com.coelhotechne.detection_system_home_api.watchActuator.api.dto.link;

import jakarta.validation.constraints.*;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.Instant;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record WatchHeartbeatRequest(
        @NotNull
        Instant recordedAt,
        @Min(0) @Max(100)
        Integer batteryPercent,
        Boolean charging,
        Boolean worn,
        Boolean doNotDisturb,
        @Min(0) @Max(260)
        Integer heartRateBpm,
        @Min(0) @Max(100)
        Integer spo2Percent,
        @DecimalMin("20.0") @DecimalMax("45.0")
        Double skinTemperatureC,
        @Min(0) @Max(200_000)
        Integer stepsToday,
        @DecimalMin("-90.0") @DecimalMax("90.0")
        Double latitude,
        @DecimalMin("-180.0") @DecimalMax("180.0")
        Double longitude,
        @PositiveOrZero @Max(100_000)
        Double locationAccuracyM,
        @Min(-150) @Max(0)
        Integer rssiDbm,
        @Size(max = 40)
        String firmwareVersion
) {
}
