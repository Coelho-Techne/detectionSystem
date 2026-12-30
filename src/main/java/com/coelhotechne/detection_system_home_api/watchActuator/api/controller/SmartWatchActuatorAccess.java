package com.coelhotechne.detection_system_home_api.watchActuator.api.controller;

final class SmartWatchActuatorAccess {
    static final String WATCH = "hasAuthority('DEVICE_SMART_WATCH')";
    static final String READ = "hasAnyRole('ADMIN','TECHNICIAN','HOME_USER','AI_USER') and @agentGuard.check('DEVICE_READ')";
    static final String READ_EDIT = "hasAnyRole('ADMIN','TECHNICIAN')";
    static final String SEND_AUDIO = "hasAnyRole('ADMIN','TECHNICIAN','HOME_USER')";
    static final String ONLY_ADM = "hasRole('ADMIN')";

    private SmartWatchActuatorAccess(){}
}
