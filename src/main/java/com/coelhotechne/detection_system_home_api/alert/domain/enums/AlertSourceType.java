package com.coelhotechne.detection_system_home_api.alert.domain.enums;

import com.coelhotechne.detection_system_home_api.detection.domain.enums.DetectionDeviceType;

public enum AlertSourceType {
    SENSOR,
    CAMERA,
    DEVICE,
    SYSTEM;

    public static AlertSourceType of(DetectionDeviceType deviceType){
        if (deviceType == null){
            return SYSTEM;
        }

        return switch (deviceType){
            case SENSOR -> SENSOR;
            case CAMERA -> CAMERA;
            default -> DEVICE;
        };
    }
}
