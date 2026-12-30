package com.coelhotechne.detection_system_home_api.serverCoupling.event;

import com.coelhotechne.detection_system_home_api.serverCoupling.domain.enums.SystemNodeRole;

import java.time.Instant;
import java.util.UUID;

public record SystemNodeConnectivityEvent(
        UUID nodeId,
        String nodeIdentifier,
        SystemNodeRole role,
        boolean online,
        Instant occurredAt
) {
}
