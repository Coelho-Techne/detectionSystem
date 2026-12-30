package com.coelhotechne.detection_system_home_api.serverCoupling.api.dto;

import com.coelhotechne.detection_system_home_api.globalClass.host.CpuArchitecture;
import com.coelhotechne.detection_system_home_api.globalClass.host.OsFamily;
import com.coelhotechne.detection_system_home_api.serverCoupling.domain.SystemNode;
import com.coelhotechne.detection_system_home_api.serverCoupling.domain.enums.NodeConnectionState;
import com.coelhotechne.detection_system_home_api.serverCoupling.domain.enums.SystemNodeRole;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record SystemNodeResponse (
        UUID uuid,
        Long version,
        String createdBy,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        String nodeIdentifier,
        String description,
        SystemNodeRole nodeRole,
        boolean enabled,
        NodeConnectionState connectionState,
        String hostname,
        String machineId,
        OsFamily osFamily,
        String osName,
        String osVersion,
        String kernel,
        CpuArchitecture architecture,
        Integer cpuCores,
        Long memoryMb,
        String hardwareVendor,
        String hardwareModel,
        String firmwareVersion,
        LocalDate firmwareDate,
        Long firmwareAgeDays,
        String agentVersion,
        String timeZone,
        String lastIpAddress,
        Long clockSkewMs,
        int bootCount,
        Instant lastBootDetectedAt,
        Instant firstSeenAt,
        Instant lastSeenAt
){

    public static SystemNodeResponse of(SystemNode n, LocalDate today){
        Long firmwareAge = n.getFirmwareDate() == null ? null : Math.max(0, ChronoUnit.DAYS.between(n.getFirmwareDate(),today));
        return new SystemNodeResponse(
                n.getUuid(),
                n.getVersion(),
                n.getCreatedBy(),
                n.getCreatedAt(),
                n.getUpdatedAt(),
                n.getNodeIdentifier(),
                n.getDescription(),
                n.getNodeRole(),
                n.isEnabled(),
                n.getConnectionState(),
                n.getHostname(),
                n.getMachineId(),
                n.getOsFamily(),
                n.getOsName(),
                n.getOsVersion(),
                n.getKernel(),
                n.getArchitecture(),
                n.getCpuCores(),
                n.getMemoryMb(),
                n.getHardwareVendor(),
                n.getHardwareModel(),
                n.getFirmwareVersion(),
                n.getFirmwareDate(),
                firmwareAge,
                n.getAgentVersion(),
                n.getTimeZone(),
                n.getLastIpAddress(),
                n.getClockSkewMs(),
                n.getBootCount(),
                n.getLastBootDetectedAt(),
                n.getFirstSeenAt(),
                n.getLastSeenAt()
        );
    }
}
