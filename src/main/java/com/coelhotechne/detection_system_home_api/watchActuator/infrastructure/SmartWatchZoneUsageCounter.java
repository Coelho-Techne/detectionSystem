package com.coelhotechne.detection_system_home_api.watchActuator.infrastructure;

import com.coelhotechne.detection_system_home_api.zone.infrastructure.ZoneUsageCounter;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class SmartWatchZoneUsageCounter implements ZoneUsageCounter {

    private final SmartWatchActuatorRepository repository;

    public SmartWatchZoneUsageCounter(SmartWatchActuatorRepository repository){
        this.repository = repository;
    }

    @Override
    public String name() {
        return "smartwatch";
    }

    @Override
    public long countByZone(UUID zoneId) {
        return repository.countByZoneUuid(zoneId);
    }
}
