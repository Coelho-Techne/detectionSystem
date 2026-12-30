package com.coelhotechne.detection_system_home_api.watchActuator.api.dto.link;


import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchAlertResponseAction;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.util.UUID;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record WatchAlertResponseRequest(
        @NotNull
        WatchAlertResponseAction responseAction,
        @Size(max = 500)
        String note,
        UUID audioClipId
) {
}
