package com.coelhotechne.detection_system.device.infrastructure;

import com.coelhotechne.detection_system.zone.infrastructure.ZoneUsageCounter;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class SubscriptionZoneUsageCounter implements ZoneUsageCounter {

    private final DeviceAlertSubscriptionRepository repository;

    public  SubscriptionZoneUsageCounter(DeviceAlertSubscriptionRepository repository){
        this.repository = repository;
    }

    @Override
    public String name() {
        return "subscription";
    }

    @Override
    public long countByZone(UUID zoneId) {
        return repository.countByZoneUuid(zoneId);
    }
}
