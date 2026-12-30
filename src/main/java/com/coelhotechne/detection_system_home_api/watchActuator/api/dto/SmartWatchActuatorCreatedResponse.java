package com.coelhotechne.detection_system_home_api.watchActuator.api.dto;


import com.fasterxml.jackson.annotation.JsonUnwrapped;

public record SmartWatchActuatorCreatedResponse(
        @JsonUnwrapped
        SmartWatchActuatorResponse watch,
        String accessKey
) {
}
