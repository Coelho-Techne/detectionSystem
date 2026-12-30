package com.coelhotechne.detection_system_home_api.watchActuator.api.dto;

import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.SmartWatchClass;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchCapability;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchConnectivity;

import java.util.Set;
import java.util.UUID;

public interface SmartWatchActuatorData {
    String deviceName();
    SmartWatchClass deviceClass();
    String manufacturer();
    String model();
    String firmwareVersion();
    String hardwareRevision();
    Integer batteryLevel();
    Set<WatchConnectivity> connectivity();
    Set<WatchCapability> capabilities();
    Integer samplingIntervalMs();
    String dataProtocolVersion();
    Boolean rawDataSupported();
    Boolean status();
    UUID zoneId();
    UUID wearerUserId();
    Boolean canAcknowledgeAlerts();
    Boolean canResolveAlerts();
}
