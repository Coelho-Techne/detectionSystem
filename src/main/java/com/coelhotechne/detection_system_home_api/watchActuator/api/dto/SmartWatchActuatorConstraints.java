package com.coelhotechne.detection_system_home_api.watchActuator.api.dto;

final class SmartWatchActuatorConstraints {
    static final String SERIAL_PATTERN = "^[A-Za-z0-9._-]+$";
    static final String PROTOCOL_PATTERN = "^[A-Za-z0-9._ /-]*$";
    static final long SAMPLING_MAX_MS = 3_600_000L; // 1 h

    private SmartWatchActuatorConstraints(){}
}
