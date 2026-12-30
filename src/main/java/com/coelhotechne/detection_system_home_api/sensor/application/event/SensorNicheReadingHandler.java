package com.coelhotechne.detection_system_home_api.sensor.application.event;

import com.coelhotechne.detection_system_home_api.sensor.domain.Sensor;
import com.coelhotechne.detection_system_home_api.sensor.domain.enums.SensorNiche;
import com.coelhotechne.detection_system_home_api.sensor.domain.payload.SensorDetectionPayload;

public interface SensorNicheReadingHandler {
    SensorNiche niche();
    void handler(Sensor sensor, SensorDetectionPayload detectionPayload);
}
