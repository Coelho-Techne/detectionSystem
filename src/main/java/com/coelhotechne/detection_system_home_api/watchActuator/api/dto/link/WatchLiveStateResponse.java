package com.coelhotechne.detection_system_home_api.watchActuator.api.dto.link;

import com.coelhotechne.detection_system_home_api.watchActuator.domain.WatchLiveState;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchEventType;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.Instant;
import java.util.UUID;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record WatchLiveStateResponse(
        UUID watchId,
        Integer batteryPercent,
        Boolean charging,
        Boolean worn,
        Boolean doNotDisturb,
        Integer heartRateBpm,
        Integer spo2Percent,
        Double skinTemperatureC,
        Integer stepsToday,
        Double latitude,
        Double longitude,
        Double locationAccuracyM,
        Integer rssiDbm,
        String reportedFirmware,
        Instant lastRecordedAt,
        Instant lastReceivedAt,
        WatchEventType lastEventType,
        Instant lastEventAt
) {
    public static WatchLiveStateResponse of(WatchLiveState s){
        return new WatchLiveStateResponse(
                s.getWatchId(),
                s.getBatteryPercent(),
                s.getCharging(),
                s.getWorn(),
                s.getDoNotDisturb(),
                s.getHeartRateBpm(),
                s.getSpo2Percent(),
                s.getSkinTemperatureC(),
                s.getStepsToday(),
                s.getLatitude(),
                s.getLongitude(),
                s.getLocationAccuracyM(),
                s.getRssiDbm(),
                s.getReportedFirmware(),
                s.getLastRecordedAt(),
                s.getLastReceivedAt(),
                s.getLastEventType(),
                s.getLastEventAt()
        );
    }
}
