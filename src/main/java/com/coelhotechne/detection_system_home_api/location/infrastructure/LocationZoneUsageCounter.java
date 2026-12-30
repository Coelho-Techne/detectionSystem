package com.coelhotechne.detection_system_home_api.location.infrastructure;

import com.coelhotechne.detection_system_home_api.zone.infrastructure.ZoneUsageCounter;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class LocationZoneUsageCounter implements ZoneUsageCounter {
    private final LocationRepository repository;

    public LocationZoneUsageCounter(LocationRepository repository){
        this.repository = repository;
    }

    @Override
    public String name() {
        return "location";
    }

    @Override
    public long countByZone(UUID zoneId) {
        return repository.countByZoneUuid(zoneId);
    }
}
