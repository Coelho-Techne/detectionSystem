package com.coelhotechne.detection_system.serverCoupling.api.dto;

import com.coelhotechne.detection_system.globalClass.host.CpuArchitecture;
import com.coelhotechne.detection_system.globalClass.host.OsFamily;
import com.coelhotechne.detection_system.serverCoupling.domain.enums.SystemNodeRole;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.Instant;
import java.util.UUID;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record NodeHeartbeatResponse(
        UUID nodeId,
        String nodeIdentifier,
        SystemNodeRole nodeRole,
        OsFamily osFamily,
        CpuArchitecture architecture,
        Instant serverTime,
        long heartbeatIntervalSeconds,
        Long clockSkewMs,
        boolean clockSkewWarning,
        boolean rebootDetected
) {
}
