package com.coelhotechne.detection_system_home_api.serverCoupling.api.dto;

import com.coelhotechne.detection_system_home_api.serverCoupling.domain.SystemNode;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@Component
public class SystemNodeMapper {

    public void apply(SystemNode entity){}

    public SystemNodeResponse toResponse(SystemNode entity,LocalDate today){
        Long firmwareAge = entity.getFirmwareDate() == null ? null : Math.max(0, ChronoUnit.DAYS.between(entity.getFirmwareDate(),today));
        return new SystemNodeResponse(
                entity.getUuid(),
                entity.getVersion(),
                entity.getCreatedBy(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getNodeIdentifier(),
                entity.getDescription(),
                entity.getNodeRole(),
                entity.isEnabled(),
                entity.getConnectionState(),
                entity.getHostname(),
                entity.getMachineId(),
                entity.getOsFamily(),
                entity.getOsName(),
                entity.getOsVersion(),
                entity.getKernel(),
                entity.getArchitecture(),
                entity.getCpuCores(),
                entity.getMemoryMb(),
                entity.getHardwareVendor(),
                entity.getHardwareModel(),
                entity.getFirmwareVersion(),
                entity.getFirmwareDate(),
                firmwareAge,
                entity.getAgentVersion(),
                entity.getTimeZone(),
                entity.getLastIpAddress(),
                entity.getClockSkewMs(),
                entity.getBootCount(),
                entity.getLastBootDetectedAt(),
                entity.getFirstSeenAt(),
                entity.getLastSeenAt()
        );
    }

    public static String trimToNull(String value){
        if (value == null || value.isBlank()){
            return null;
        }
        String trimmed = value.trim();

        return trimmed.isEmpty() ? null : trimmed;
    }
}
