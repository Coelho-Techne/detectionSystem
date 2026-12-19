package com.coelhotechne.detection_system.watchActuator.api.dto;


import com.fasterxml.jackson.annotation.JsonUnwrapped;

public record SmartWatchActuatorCreatedResponse(
        @JsonUnwrapped
        SmartWatchActuatorResponse watch,
        String accessKey
) {
}
