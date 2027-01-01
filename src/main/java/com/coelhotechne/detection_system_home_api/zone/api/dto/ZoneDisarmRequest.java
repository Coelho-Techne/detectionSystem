package com.coelhotechne.detection_system_home_api.zone.api.dto;

import jakarta.validation.constraints.Future;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.Instant;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record ZoneDisarmRequest (
        @Future
        Instant until
){
}
