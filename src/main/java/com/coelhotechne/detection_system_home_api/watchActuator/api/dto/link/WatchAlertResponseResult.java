package com.coelhotechne.detection_system_home_api.watchActuator.api.dto.link;

import com.coelhotechne.detection_system_home_api.alert.domain.enums.AlertStatus;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchAlertDeliveryStatus;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchAlertResponseAction;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.Instant;
import java.util.UUID;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record WatchAlertResponseResult(
        UUID alertId,
        WatchAlertResponseAction action,
        AlertStatus status,
        WatchAlertDeliveryStatus deliveryStatus,
        Instant respondedAt
) {
}
