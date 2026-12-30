package com.coelhotechne.detection_system_home_api.sensor.application.homologation;

public interface SensorSelfTestPublisher {
    void publish(SensorSelfTestRequest request);
}
