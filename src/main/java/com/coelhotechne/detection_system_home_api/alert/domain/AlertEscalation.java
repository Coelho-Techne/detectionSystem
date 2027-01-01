package com.coelhotechne.detection_system_home_api.alert.domain;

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
@Table(name = "alert_escalation",
 indexes = @Index(name = "idx_alert_escalation_last",columnList = "last_escalated_at"))
public class AlertEscalation {

    @Id
    @Column(name = "alert_uuid")
    private UUID alertId;

    @Column(name = "escalation_level",nullable = false)
    private int level;
    @Column(name = "last_escalated_at",nullable = false)
    private Instant lastEscalatedAt;

    public AlertEscalation(UUID alertId){
        this.alertId = Objects.requireNonNull(alertId,"alertId is required");
    }

    public int escalate(Instant now){
        this.lastEscalatedAt = Objects.requireNonNull(now,"now is required");
        return ++level;
    }
}
