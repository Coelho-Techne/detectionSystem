package com.coelhotechne.detection_system.watchActuator.api.dto.link;

import com.coelhotechne.detection_system.alert.domain.enums.AlertCategory;
import com.coelhotechne.detection_system.alert.domain.enums.AlertStatus;
import com.coelhotechne.detection_system.alert.domain.enums.Severity;
import com.coelhotechne.detection_system.watchActuator.domain.WatchAlertProfile;
import com.coelhotechne.detection_system.watchActuator.domain.enums.WatchAlertDeliveryStatus;
import com.coelhotechne.detection_system.watchActuator.domain.enums.WatchAlertResponseAction;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record WatchInboxItem(
        UUID alertId,
        String title,
        String description,
        Severity severity,
        AlertCategory category,
        AlertStatus alertStatus,
        UUID zoneId,
        String zoneName,
        Instant lastOccurredAt,
        WatchAlertDeliveryStatus deliveryStatus,
        Instant queuedAt,
        WatchAlertResponseAction responseAction,
        WatchAlertProfile profile,
        List<UUID> audioClipIds,
        List<WatchAlertResponseAction> allowedResponses
) {
}
