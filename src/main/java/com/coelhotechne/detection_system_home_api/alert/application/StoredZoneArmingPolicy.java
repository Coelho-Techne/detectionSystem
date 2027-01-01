package com.coelhotechne.detection_system_home_api.alert.application;

import com.coelhotechne.detection_system_home_api.zone.application.ZoneArmingService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.UUID;

@Primary
@Component
@RequiredArgsConstructor
public class StoredZoneArmingPolicy implements ZoneArmingPolicy {

    private final ZoneArmingService armingService;

    @Override
    public boolean isArmed(UUID zoneId, Instant at) {
        return zoneId == null || armingService.isArmed(zoneId,at);
    }
}
