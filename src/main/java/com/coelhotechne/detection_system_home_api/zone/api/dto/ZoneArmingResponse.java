package com.coelhotechne.detection_system_home_api.zone.api.dto;

import com.coelhotechne.detection_system_home_api.zone.domain.ZoneArmingEvent;

import java.time.Instant;
import java.util.UUID;

public record ZoneArmingResponse (
        UUID zoneId,
        boolean armed,
        Instant disarmedUntil,
        String changedBy,
        Instant changedAt
){
    public static ZoneArmingResponse of(UUID zoneId, ZoneArmingEvent event, Instant at){
        return event == null ? new ZoneArmingResponse(zoneId,true,null,null,null):
                new ZoneArmingResponse(zoneId,event.isArmedAt(at),event.getDisarmedUntil(),event.getChangedBy(),event.getChangedAt());
    }
}
