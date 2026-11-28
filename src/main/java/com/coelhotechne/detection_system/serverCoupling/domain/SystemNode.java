package com.coelhotechne.detection_system.serverCoupling.domain;


import com.coelhotechne.detection_system.globalClass.entities.BaseEntity;
import com.coelhotechne.detection_system.globalClass.host.CpuArchitecture;
import com.coelhotechne.detection_system.globalClass.host.OsFamily;
import com.coelhotechne.detection_system.serverCoupling.domain.enums.NodeConnectionState;
import com.coelhotechne.detection_system.serverCoupling.domain.enums.SystemNodeRole;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import java.util.regex.Pattern;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EqualsAndHashCode(callSuper = true,onlyExplicitlyIncluded = true)
@Table(name = "system_node",indexes = @Index(name = "idx_system_node_connection",columnList = "connection_state, last_seen_at"))
public class SystemNode extends BaseEntity {

    public static final int IDENTIFIER_MAX = 100;
    public static final Pattern IDENTIFIER_PATTERN = Pattern.compile("[a-z0-9._-]{1,"+IDENTIFIER_MAX+"}");

    @Column(name = "node_identifier", nullable = false,unique = true,length = IDENTIFIER_MAX,updatable = false)
    private String nodeIdentifier;
    @Column(name = "description")
    private String description;
    @Enumerated(EnumType.STRING)
    @Column(name = "node_role",nullable = false,length = 30)
    private SystemNodeRole nodeRole;
    @Column(name = "enabled", nullable = false)
    private boolean enabled;

    /** Hash SHA-256 da chave. A chave em texto só aparece no cadastro e na rotação. */
    @Getter(AccessLevel.NONE)
    @Column(name = "access_key", nullable = false, unique = true)
    private String accessKey;

    @Enumerated(EnumType.STRING)
    @Column(name = "connection_state", nullable = false, length = 20)
    private NodeConnectionState connectionState;

    // ---------- informado pela máquina ----------
    @Column(name = "hostname", length = 255)
    private String hostname;
    @Column(name = "machine_id", length = 128)
    private String machineId;
    @Column(name = "boot_id", length = 128)
    private String bootId;
    @Enumerated(EnumType.STRING)
    @Column(name = "os_family", length = 20)
    private OsFamily osFamily;
    @Column(name = "os_name", length = 100)
    private String osName;
    @Column(name = "os_version", length = 100)
    private String osVersion;
    @Column(name = "kernel", length = 150)
    private String kernel;
    @Enumerated(EnumType.STRING)
    @Column(name = "architecture", length = 20)
    private CpuArchitecture architecture;
    @Column(name = "cpu_cores")
    private Integer cpuCores;
    @Column(name = "memory_mb")
    private Long memoryMb;
    @Column(name = "hardware_vendor", length = 100)
    private String hardwareVendor;
    @Column(name = "hardware_model", length = 100)
    private String hardwareModel;
    @Column(name = "firmware_version", length = 100)
    private String firmwareVersion;
    @Column(name = "firmware_date")
    private LocalDate firmwareDate;
    @Column(name = "agent_version", length = 50)
    private String agentVersion;
    @Column(name = "time_zone", length = 64)
    private String timeZone;

    // ---------- observado pelo servidor ----------
    /** IP de onde veio o último heartbeat (visto pelo servidor, não informado pela máquina). */
    @Column(name = "last_ip_address", length = 64)
    private String lastIpAddress;
    /** Relógio da máquina menos relógio do servidor, em ms, no último heartbeat que trouxe node_time. */
    @Column(name = "clock_skew_ms")
    private Long clockSkewMs;
    @Column(name = "boot_count", nullable = false)
    private int bootCount;
    @Column(name = "last_boot_detected_at")
    private Instant lastBootDetectedAt;
    @Column(name = "first_seen_at")
    private Instant firstSeenAt;
    @Column(name = "last_seen_at")
    private Instant lastSeenAt;
}
