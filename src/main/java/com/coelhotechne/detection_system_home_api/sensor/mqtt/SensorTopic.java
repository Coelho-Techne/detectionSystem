package com.coelhotechne.detection_system_home_api.sensor.mqtt;

import java.util.UUID;

public record SensorTopic(UUID sensorId, String eventType) {
}
