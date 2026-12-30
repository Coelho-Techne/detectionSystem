package com.coelhotechne.detection_system_home_api.device.api.dto.auth;

import com.coelhotechne.detection_system_home_api.device.domain.enums.DeviceMessage;

public record DeviceAuthResponse(
        DeviceMessage result,
        String message
) {
}