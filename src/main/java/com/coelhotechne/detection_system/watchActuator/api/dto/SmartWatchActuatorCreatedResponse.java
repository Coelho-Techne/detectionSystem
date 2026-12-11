package com.coelhotechne.detection_system.watchActuator.api.dto;

import com.coelhotechne.detection_system.batterysupply.domain.PowerSupply;
import com.coelhotechne.detection_system.watchActuator.domain.enums.SmartWatchClass;

public record SmartWatchActuatorCreatedResponse(
        String deviceName,
        String serialNumber,
        SmartWatchClass deviceClass,
        String manufacturer,
        String model,
        PowerSupply powerSupply,
        Integer batteryLevel
) {
}
