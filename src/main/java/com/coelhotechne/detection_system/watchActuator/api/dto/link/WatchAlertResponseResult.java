package com.coelhotechne.detection_system.watchActuator.api.dto.link;

import com.coelhotechne.detection_system.alert.domain.enums.AlertStatus;
import com.coelhotechne.detection_system.watchActuator.domain.enums.WatchAlertDeliveryStatus;
import com.coelhotechne.detection_system.watchActuator.domain.enums.WatchAlertResponseAction;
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
