package com.coelhotechne.detection_system_home_api.cam.infrastructure;

import com.coelhotechne.detection_system_home_api.zone.infrastructure.ZoneUsageCounter;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class CamZoneUsageCounter implements ZoneUsageCounter {

    private final CamRepository camRepository;

    public CamZoneUsageCounter(CamRepository repository){
        this.camRepository = repository;
    }

    @Override
    public String name() {
        return "cam";
    }

    @Override
    public long countByZone(UUID zoneId) {
        return camRepository.countByZoneUuid(zoneId);
    }
}
