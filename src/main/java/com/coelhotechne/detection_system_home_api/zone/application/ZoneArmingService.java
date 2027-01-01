package com.coelhotechne.detection_system_home_api.zone.application;

import com.coelhotechne.detection_system_home_api.zone.api.dto.ZoneArmingResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.time.Instant;
import java.util.UUID;

public interface ZoneArmingService {
    boolean isArmed(UUID zoneId, Instant at);
    ZoneArmingResponse current(UUID zoneId);
    Page<ZoneArmingResponse> history(UUID zoneId, Pageable pageable);
    ZoneArmingResponse arm(UUID zoneId, String user);
    ZoneArmingResponse disarm(UUID zoneId, Instant until, String user);
}
