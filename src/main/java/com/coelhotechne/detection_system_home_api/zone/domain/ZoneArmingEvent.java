package com.coelhotechne.detection_system_home_api.zone.domain;


import com.coelhotechne.detection_system_home_api.zone.api.dto.ZoneArmingResponse;
import com.coelhotechne.detection_system_home_api.zone.domain.enums.ZoneArmingMode;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.Instant;
import java.util.Objects;

@Entity
@Getter
@NoArgsConstructor(access =  AccessLevel.PROTECTED)
@Table(name = "zone_arming_event",
indexes = @Index(name = "idx_zone_arming_zone_changed",columnList = "zone_id, changed_at, id"))
public class ZoneArmingEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY,optional = false)
    @JoinColumn(name = "zone_id",nullable = false,updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Zone zone;

    @Enumerated(EnumType.STRING)
    @Column(name = "arming_mode",nullable = false,length = 10,updatable = false)
    private ZoneArmingMode mode;

    @Column(name = "disarmed_until",updatable = false)
    private Instant disarmedUntil;
    @Column(name = "changed_by",nullable = false,updatable = false)
    private String changedBy;
    @Column(name = "changed_at",nullable = false,updatable = false)
    private Instant changedAt;

    private ZoneArmingEvent(Zone zone, ZoneArmingMode mode,Instant disarmedUntil,String changedBy,Instant changedAt){
        this.zone = Objects.requireNonNull(zone,"zone is required");
        this.mode = mode;
        this.disarmedUntil = disarmedUntil;
        this.changedBy = Objects.requireNonNull(changedBy,"changedBy is required");
        this.changedAt = Objects.requireNonNull(changedAt,"changedAt is required");
    }

    public static ZoneArmingEvent arm(Zone zone,String user, Instant now){
        return new ZoneArmingEvent(zone,ZoneArmingMode.ARMED,null,user,now);
    }
    public static ZoneArmingEvent disarm(Zone zone,Instant until,String user, Instant now){
        return new ZoneArmingEvent(zone,ZoneArmingMode.DISARMED,until,user,now);
    }

    public boolean isArmed(Instant at){
        return mode == ZoneArmingMode.ARMED || (disarmedUntil != null && !at.isBefore(disarmedUntil));
    }


}
