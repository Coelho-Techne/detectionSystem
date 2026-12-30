package com.coelhotechne.detection_system_home_api.sensor.infrastructure;

import com.coelhotechne.detection_system_home_api.zone.infrastructure.ZoneUsageCounter;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class SensorZoneUsageCounter implements ZoneUsageCounter {

    private final SensorRepository repository;

    public SensorZoneUsageCounter(SensorRepository repository){
        this.repository = repository;
    }

    @Override
    public String name() {
        return "sensor";
    }

    @Override
    public long countByZone(UUID zoneId) {
        return repository.countByZoneUuid(zoneId);
    }
}
