package com.coelhotechne.detection_system_home_api.watchActuator.domain;

import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchEventType;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "smart_watch_live_state")
public class WatchLiveState {
    @Id
    @Column(name = "watch_uuid")
    private UUID watchId;
    @Column(name = "battery_percent")
    private Integer batteryPercent;
    @Column(name = "charging")
    private Boolean charging;
    @Column(name = "worn")
    private Boolean worn;
    @Column(name = "do_not_disturb")
    private Boolean doNotDisturb;
    @Column(name = "heart_rate_bpm")
    private Integer heartRateBpm;
    @Column(name = "spo2_percent")
    private Integer spo2Percent;
    @Column(name = "skin_temperature_c")
    private Double skinTemperatureC;
    @Column(name = "steps_today")
    private Integer stepsToday;
    @Column(name = "latitude")
    private Double latitude;
    @Column(name = "longitude")
    private Double longitude;
    @Column(name = "location_accuracy_m")
    private Double locationAccuracyM;
    @Column(name = "rssi_dbm")
    private Integer rssiDbm;
    @Column(name = "reported_firmware", length = 40)
    private String reportedFirmware;
    @Column(name = "last_recorded_at")
    private Instant lastRecordedAt;
    @Column(name = "last_received_at")
    private Instant lastReceivedAt;
    @Enumerated(EnumType.STRING)
    @Column(name = "last_event_type", length = 30)
    private WatchEventType lastEventType;
    @Column(name = "last_event_at")
    private Instant lastEventAt;

    public WatchLiveState(UUID watchId){
        this.watchId = Objects.requireNonNull(watchId,"watchId is required");
    }

    public boolean apply(Snapshot s,Instant receivedAt){
        if (lastRecordedAt != null && s.recordedAt.isBefore(lastRecordedAt)){
            return false;
        }
        this.batteryPercent = s.batteryPercent();
        this.charging = s.charging();
        this.worn = s.worn();
        this.doNotDisturb = s.doNotDisturb();
        this.heartRateBpm = s.heartRateBpm();
        this.spo2Percent = s.spo2Percent();
        this.skinTemperatureC = s.skinTemperatureC();
        this.stepsToday = s.stepsToday();
        if (s.latitude != null && s.longitude !=null){
            this.latitude = s.latitude;
            this.longitude = s.longitude;
            this.locationAccuracyM = s.locationAccuracyM;
        }
        this.rssiDbm = s.rssiDbm;
        if (s.firmwareVersion()!=null){
            this.reportedFirmware = s.firmwareVersion();
        }

        this.lastRecordedAt = s.recordedAt();
        this.lastReceivedAt = receivedAt;
        return true;
    }

    public void apply(WatchEvent e){
        if (lastEventAt != null && e.getOccurredAt().isBefore(lastEventAt)){
            return;
        }
        this.lastEventType = e.getEventType();
        this.lastEventAt = e.getOccurredAt();
        this.lastReceivedAt = e.getReceivedAt();
        if (e.getEventType() == WatchEventType.OFF_WRIST){
            this.worn = false;
        }else if (e.getEventType() == WatchEventType.ON_WRIST){
            this.worn = true;
        }
        if (e.getLatitude() != null && e.getLongitude() !=null){
            this.latitude = e.getLatitude();
            this.longitude = e.getLongitude();
        }
    }

    public record Snapshot(
            Instant recordedAt,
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
            String firmwareVersion
    ){

    }

}
