package com.coelhotechne.detection_system_home_api.watchActuator.api.dto;


import com.coelhotechne.detection_system_home_api.batterysupply.domain.PowerSupply;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.SmartWatchClass;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchCapability;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchConnectivity;
import com.fasterxml.jackson.annotation.JsonFormat;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.UUID;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record SmartWatchActuatorResponse(
        UUID uuid,
        Long version,
        String createdBy,
        String lastModifiedBy,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd/MM/yyyy HH:mm:ss")
        LocalDateTime createdAt,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd/MM/yyyy HH:mm:ss")
        LocalDateTime updatedAt,
        String deviceName,
        String serialNumber,
        SmartWatchClass deviceClass,
        String manufacturer,
        String model,
        String firmwareVersion,
        String hardwareRevision,
        PowerSupply powerSupply,
        Integer batteryLevel,
        Set<WatchConnectivity> connectivity,
        Set<WatchCapability> capabilities,
        Integer samplingIntervalMs,
        String dataProtocolVersion,
        Boolean rawDataSupported,
        Boolean status,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "dd/MM/yyyy HH:mm:ss")
        LocalDateTime lastCommunication,
        UUID controllerNodeId,
        Instant coupledAt,
        UUID zoneId,
        String zoneName,
        UUID wearerUserId,
        Boolean canAcknowledgeAlerts,
        Boolean canResolveAlerts
){
}
