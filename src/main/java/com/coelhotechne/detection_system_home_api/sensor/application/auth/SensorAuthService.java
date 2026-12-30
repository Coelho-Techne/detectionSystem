package com.coelhotechne.detection_system_home_api.sensor.application.auth;

import com.coelhotechne.detection_system_home_api.globalClass.security.IssuedAccessKeyResponse;
import com.coelhotechne.detection_system_home_api.sensor.domain.Sensor;

import java.util.Optional;
import java.util.UUID;

public interface SensorAuthService {
    Optional<Sensor>authenticate(UUID uuid,String rawAccessKey);
    void requireValidAccessKey(UUID sensorId, String rawAccessKey);
    IssuedAccessKeyResponse issueAccessKey(UUID sensorId);
}
