package com.coelhotechne.detection_system.watchActuator.api.controller;

final class SmartWatchActuatorAccess {
    static final String NODE = "hasAuthority('SYSTEM_NODE')";
    static final String READ_EDIT = "hasAnyRole('ADMIN','TECHNICIAN')";
    static final String ONLY_ADM = "hasRole('ADMIN')";

    private SmartWatchActuatorAccess(){}
}
