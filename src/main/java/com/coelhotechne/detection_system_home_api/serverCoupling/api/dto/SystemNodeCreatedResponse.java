package com.coelhotechne.detection_system_home_api.serverCoupling.api.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record SystemNodeCreatedResponse(
        @JsonUnwrapped
        SystemNodeResponse node,
        String accessKey
) {
}
