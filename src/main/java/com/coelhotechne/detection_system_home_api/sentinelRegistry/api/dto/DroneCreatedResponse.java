package com.coelhotechne.detection_system_home_api.sentinelRegistry.api.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

public record DroneCreatedResponse (
        @JsonUnwrapped
        DroneResponse droneResponse,
        String accessKey
){
}
