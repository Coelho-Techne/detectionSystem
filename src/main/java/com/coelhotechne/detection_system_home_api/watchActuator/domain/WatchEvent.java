package com.coelhotechne.detection_system_home_api.watchActuator.domain;

import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchEventType;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "smart_watch_event",
        indexes = {
                @Index(name = "idx_smart_watch_event_time", columnList = "watch_uuid, occurred_at"),
                @Index(name = "idx_smart_watch_event_type", columnList = "event_type, occurred_at")
        },
        uniqueConstraints = @UniqueConstraint(name = "uk_smart_watch_event", columnNames = {"watch_uuid", "event_id"}))
public class WatchEvent {
    public static final int MESSAGE_MAX = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID uuid;

    @Column(name = "watch_uuid", nullable = false, updatable = false)
    private UUID watchId;

    @Column(name = "event_id", nullable = false, updatable = false)
    private UUID eventId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 30, updatable = false)
    private WatchEventType eventType;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    @Column(name = "message", length = MESSAGE_MAX, updatable = false)
    private String message;

    @Column(name = "latitude", updatable = false)
    private Double latitude;

    @Column(name = "longitude", updatable = false)
    private Double longitude;

    @Column(name = "heart_rate_bpm", updatable = false)
    private Integer heartRateBpm;

    @Column(name = "audio_clip_uuid", updatable = false)
    private UUID audioClipId;

    public WatchEvent(UUID watchId, UUID eventId, WatchEventType eventType, Instant occurredAt, Instant receivedAt,
                      String message, Double latitude, Double longitude, Integer heartRateBpm, UUID audioClipId) {
        this.watchId = Objects.requireNonNull(watchId, "watchId is required");
        this.eventId = Objects.requireNonNull(eventId, "eventId is required");
        this.eventType = Objects.requireNonNull(eventType, "eventType is required");
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt is required");
        this.receivedAt = Objects.requireNonNull(receivedAt, "receivedAt is required");
        this.message = message == null || message.length() <= MESSAGE_MAX ? message : message.substring(0, MESSAGE_MAX);
        this.latitude = latitude;
        this.longitude = longitude;
        this.heartRateBpm = heartRateBpm;
        this.audioClipId = audioClipId;
    }
}
