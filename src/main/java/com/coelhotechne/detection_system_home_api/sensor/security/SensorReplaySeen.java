package com.coelhotechne.detection_system_home_api.sensor.security;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "sensor_replay_seen")
@Getter
@NoArgsConstructor
public class SensorReplaySeen {
    @Id
    @Column(name = "replay_key",length = 120,nullable = false,updatable = false)
    private String replayKey;
    @Column(name = "seen_epoch",nullable = false,updatable = false)
    private long seenEpoch;
    @Column(name = "owner",length = 64,nullable = false)
    private String owner;
    @Column(name = "claimed_at",nullable = false)
    private long claimedAt;
    @Column(name = "confirmed",nullable = false)
    private boolean confirmed;
}
