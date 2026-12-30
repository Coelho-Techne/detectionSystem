package com.coelhotechne.detection_system_home_api.watchActuator.api.dto;

import com.coelhotechne.detection_system_home_api.batterysupply.domain.PowerSupply;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.SmartWatchClass;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchCapability;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchConnectivity;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.util.Set;
import java.util.UUID;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record SmartWatchActuatorCreateRequest(
        @NotBlank @Size(max = 60)
        String deviceName,
        @NotBlank @Size(max = 100) @Pattern(regexp = SmartWatchActuatorConstraints.SERIAL_PATTERN)
        String serialNumber,
        @NotNull
        SmartWatchClass deviceClass,
        @NotBlank @Size(max = 80)
        String manufacturer,
        @NotBlank @Size(max = 100)
        String model,
        @NotBlank @Size(max = 40)
        String firmwareVersion,
        @NotBlank @Size(max = 30)
        String hardwareRevision,
        @NotNull @Valid
        PowerSupply powerSupply,
        @PositiveOrZero @Max(100)
        Integer batteryLevel,
        @NotNull
        Set<WatchConnectivity> connectivity,
        @NotNull
        Set<WatchCapability> capabilities,
        @Positive @Max(SmartWatchActuatorConstraints.SAMPLING_MAX_MS)
        Integer samplingIntervalMs,
        @NotBlank @Size(max = 20) @Pattern(regexp = SmartWatchActuatorConstraints.PROTOCOL_PATTERN)
        String dataProtocolVersion,

        Boolean rawDataSupported,
        Boolean status,

        UUID zoneId,
        UUID wearerUserId,
        Boolean canAcknowledgeAlerts,
        Boolean canResolveAlerts
) implements SmartWatchActuatorData{
}
