package com.coelhotechne.detection_system_home_api.telemetry.api.controller;

final class TelemetryAccess {
    static final String READ = "hasAnyRole('ADMIN','TECHNICIAN','HOME_USER','AI_USER')"
            + " and @agentGuard.check('TELEMETRY_READ')";
    static final String WRITE = "hasAnyRole('ADMIN','TECHNICIAN')";
    static final String DELETE = "hasRole('ADMIN')";
    private TelemetryAccess(){}
}
