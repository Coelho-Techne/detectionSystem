package com.coelhotechne.detection_system_home_api.alert.event;

import com.coelhotechne.detection_system_home_api.alert.domain.enums.AlertStatus;
import com.coelhotechne.detection_system_home_api.alert.domain.enums.Severity;

import java.util.UUID;

public record AlertChangedEvent(
        UUID alertId,
        Change change,
        AlertStatus status,
        Severity severity,
        UUID zoneId
) {
    public enum Change{
        CREATED,
        REPEATED,
        ESCALATED,
        ACKNOWLEDGE,
        RESOLVED,
        CLEARED
    }
}
