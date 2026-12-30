package com.coelhotechne.detection_system_home_api.serverCoupling.application;

import com.coelhotechne.detection_system_home_api.serverCoupling.domain.enums.SystemNodeRole;
import org.springframework.security.core.AuthenticatedPrincipal;

import java.util.UUID;

public record SystemNodePrincipal(
        UUID nodeId,
        String nodeIdentifier,
        SystemNodeRole role
) implements AuthenticatedPrincipal {

    @Override
    public String getName() {
        return "NODE"+nodeIdentifier;
    }
}
