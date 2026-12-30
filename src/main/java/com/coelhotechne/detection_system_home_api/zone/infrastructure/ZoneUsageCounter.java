package com.coelhotechne.detection_system_home_api.zone.infrastructure;

import java.util.UUID;

public interface ZoneUsageCounter {

    String name();

    long countByZone(UUID zoneId);
}
