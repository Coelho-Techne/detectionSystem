package com.coelhotechne.detection_system_home_api.cam.api.dto.ptz;

import com.coelhotechne.detection_system_home_api.cam.domain.ptz.enums.PtzAction;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record PtzCommandRequest(
        @NotNull
        PtzAction action,
        Float value
) {
}
