package com.coelhotechne.detection_system_home_api.device.api.dto;

import jakarta.validation.constraints.NotBlank;

public record DeviceRegistrationRequest(
        @NotBlank
        String deviceName,
        @NotBlank
        String deviceType,
        @NotBlank
        String ipAddress
) {
}
