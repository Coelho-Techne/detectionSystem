package com.coelhotechne.detection_system_home_api.watchActuator.api.dto.link;

import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record WatchAlertReceiptRequest(
        @NotNull
        Receipt receipt
) {

    public enum Receipt{
        DELIVERED,
        SEEN
    }
}
