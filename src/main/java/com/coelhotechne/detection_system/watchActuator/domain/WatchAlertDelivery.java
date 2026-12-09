package com.coelhotechne.detection_system.watchActuator.domain;

import com.coelhotechne.detection_system.alert.domain.enums.Severity;
import com.coelhotechne.detection_system.watchActuator.domain.enums.WatchAlertDeliveryStatus;
import com.coelhotechne.detection_system.watchActuator.domain.enums.WatchAlertResponseAction;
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
@Table(name = "smart_watch_alert_delivery",
indexes = @Index(name = "idx_smart_watch_alert_delivery_inbox", columnList = "watch_uuid, status, queued_at"),
uniqueConstraints = @UniqueConstraint(name = "uk_smart_watch_alert_delivery", columnNames = {"watch_uuid", "alert_uuid"}))
public class WatchAlertDelivery {
    public static final int NOTE_MAX = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID uuid;

    @Column(name = "watch_uuid", nullable = false, updatable = false)
    private UUID watchId;

    @Column(name = "alert_uuid", nullable = false, updatable = false)
    private UUID alertId;

    @Enumerated(EnumType.STRING)
    @Column(name = "severity", nullable = false, length = 10)
    private Severity severity;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 12)
    private WatchAlertDeliveryStatus status;

    @Column(name = "queued_at", nullable = false)
    private Instant queuedAt;

    @Column(name = "delivered_at")
    private Instant deliveredAt;

    @Column(name = "seen_at")
    private Instant seenAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "response_action", length = 15)
    private WatchAlertResponseAction responseAction;

    @Column(name = "response_note", length = NOTE_MAX)
    private String responseNote;

    @Column(name = "response_audio_uuid")
    private UUID responseAudioId;

    @Column(name = "responded_at")
    private Instant respondedAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    public WatchAlertDelivery(UUID watchId,UUID alertId,Severity severity,Instant now){
        this.watchId = Objects.requireNonNull(watchId,"watchId is required");
        this.alertId = Objects.requireNonNull(alertId, "alertId is required");
        this.severity = Objects.requireNonNull(severity, "severity is required");
        this.status = WatchAlertDeliveryStatus.QUEUED;
        this.queuedAt = Objects.requireNonNull(now, "now is required");
    }
    public void requeue(Severity severity,Instant now){
        if (status == WatchAlertDeliveryStatus.CLOSED){
            return;
        }
        this.severity = Objects.requireNonNull(severity,"severity is required");
        this.status = WatchAlertDeliveryStatus.QUEUED;
        this.queuedAt = now;
    }

    public void markDelivered(Instant now){
        if (status==WatchAlertDeliveryStatus.QUEUED) this.status = WatchAlertDeliveryStatus.DELIVERED;
        if (deliveredAt == null)this.deliveredAt=now;
    }

    public void markSeen(Instant now){
        markDelivered(now);
        if (status == WatchAlertDeliveryStatus.DELIVERED){
            this.status = WatchAlertDeliveryStatus.SEEN;
        }
        if (seenAt == null){
            this.seenAt = now;
        }
    }

    public void respond(WatchAlertResponseAction action, String note, UUID audioId,Instant now){
        markSeen(now);
        this.responseAction = Objects.requireNonNull(action,"action is required");
        this.responseNote = note == null || note.isBlank() ? null : (note.trim().length()<=NOTE_MAX? note.trim():note.trim().substring(0,NOTE_MAX));
        this.responseAudioId = Objects.requireNonNull(audioId,"audioId is required");
        this.respondedAt = now;
        if (status != WatchAlertDeliveryStatus.CLOSED){
            this.status = WatchAlertDeliveryStatus.RESPONDED;
        }
    }

    public void close(Instant now){
        if (status != WatchAlertDeliveryStatus.CLOSED){
            this.status = WatchAlertDeliveryStatus.CLOSED;
            this.closedAt = now;
        }
    }

}
