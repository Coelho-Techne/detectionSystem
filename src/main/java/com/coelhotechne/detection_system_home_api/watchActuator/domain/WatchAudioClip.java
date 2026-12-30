package com.coelhotechne.detection_system_home_api.watchActuator.domain;


import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchAudioDirection;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchAudioFormat;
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
@Table(name = "smart_watch_audio_clip",
        indexes = {
                @Index(name = "idx_smart_watch_audio_watch", columnList = "watch_uuid, direction, created_at"),
                @Index(name = "idx_smart_watch_audio_alert", columnList = "alert_uuid"),
                @Index(name = "idx_smart_watch_audio_expires", columnList = "expires_at")
        })
public class WatchAudioClip {
    public static final int LABEL_MAX = 120;

    @Id
    @Column(name = "uuid")
    private UUID uuid;

    @Column(name = "watch_uuid", nullable = false, updatable = false)
    private UUID watchId;

    @Enumerated(EnumType.STRING)
    @Column(name = "direction", nullable = false, length = 10, updatable = false)
    private WatchAudioDirection direction;

    @Column(name = "alert_uuid", updatable = false)
    private UUID alertId;

    @Enumerated(EnumType.STRING)
    @Column(name = "audio_format", nullable = false, length = 10, updatable = false)
    private WatchAudioFormat format;

    @Column(name = "size_bytes", nullable = false, updatable = false)
    private long sizeBytes;

    @Column(name = "duration_ms", updatable = false)
    private Integer durationMs;

    @Column(name = "sha256", nullable = false, length = 64, updatable = false)
    private String sha256;

    @Column(name = "label", length = LABEL_MAX, updatable = false)
    private String label;

    @Column(name = "created_by", nullable = false, updatable = false)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "played_at")
    private Instant playedAt;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    public WatchAudioClip(UUID uuid, UUID watchId, WatchAudioDirection direction, UUID alertId, WatchAudioFormat format,
                          long sizeBytes, Integer durationMs, String sha256, String label, String createdBy,
                          Instant createdAt, Instant expiresAt) {
        this.uuid = Objects.requireNonNull(uuid, "uuid is required");
        this.watchId = Objects.requireNonNull(watchId, "watchId is required");
        this.direction = Objects.requireNonNull(direction, "direction is required");
        this.alertId = alertId;
        this.format = Objects.requireNonNull(format, "format is required");
        this.sizeBytes = sizeBytes;
        this.durationMs = durationMs;
        this.sha256 = Objects.requireNonNull(sha256, "sha256 is required");
        this.label = label == null || label.isBlank() ? null
                : (label.trim().length() <= LABEL_MAX ? label.trim() : label.trim().substring(0, LABEL_MAX));
        this.createdBy = Objects.requireNonNull(createdBy, "createdBy is required");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt is required");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt is required");
    }

    public void markPlayed(Instant now){
        if (playedAt == null){
            this.playedAt = now;
        }
    }
}
