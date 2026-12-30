package com.coelhotechne.detection_system_home_api.serverCoupling.event;

import java.util.UUID;

public record SystemNodeRemovedEvent(
        UUID nodeId,
        boolean deleted
) {
}
