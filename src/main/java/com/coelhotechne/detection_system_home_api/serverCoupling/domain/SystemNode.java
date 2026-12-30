package com.coelhotechne.detection_system_home_api.serverCoupling.domain;


import com.coelhotechne.detection_system_home_api.globalClass.entities.BaseEntity;
import com.coelhotechne.detection_system_home_api.globalClass.host.CpuArchitecture;
import com.coelhotechne.detection_system_home_api.globalClass.host.OsFamily;
import com.coelhotechne.detection_system_home_api.serverCoupling.domain.enums.NodeConnectionState;
import com.coelhotechne.detection_system_home_api.serverCoupling.domain.enums.SystemNodeRole;
import com.coelhotechne.detection_system_home_api.serverCoupling.exceptions.SystemNodeMachineMismatchException;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;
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


    // Constructors

    public SystemNode(String nodeIdentifier,SystemNodeRole nodeRole, String description,String accessKeyHash){
        this.nodeIdentifier = normalizeIdentifier(nodeIdentifier);
        this.nodeRole = Objects.requireNonNull(nodeRole,"nodeRole is required");
        this.description = description;
        this.enabled = true;
        this.connectionState = NodeConnectionState.NEVER_SEEN;
        issueAccessKey(accessKeyHash);
    }

    public static String normalizeIdentifier(String identifier){
        String id = Objects.requireNonNull(identifier,"node_identifier is required").trim().toLowerCase(Locale.ROOT);

        if (!IDENTIFIER_PATTERN.matcher(id).matches()){
            throw new IllegalArgumentException("node_identifier must match "+IDENTIFIER_PATTERN.pattern());
        }
        return id;
    }

    public void issueAccessKey(String accessKeyHash){
        this.accessKey = Objects.requireNonNull(accessKeyHash,"accessKeyHash is required");
    }

    public String accessKeyHash(){
        return accessKey;
    }

    public void update(String description, SystemNodeRole role,boolean enabled){
        this.description = description;
        this.nodeRole = Objects.requireNonNull(role,"role is required");
        this.enabled = enabled;
    }

    public void  resetMachineBinding(){
        this.machineId = null;
        this.bootId = null;
    }
    public HeartbeatOutcome heartbeat(NodePlatformReport report,String remoteIp, Long clockSkewMs,Instant now){
        Objects.requireNonNull(report,"report is required");
        Objects.requireNonNull(now,"now is required");

        String reportedMachine = normalizeMachineId(report.machineId());
        if (reportedMachine != null && this.machineId !=null && !this.machineId.equals(reportedMachine)){
            throw new SystemNodeMachineMismatchException(getUuid());
        }
        boolean camOnline = connectionState != NodeConnectionState.ONLINE;
        String reportedBoot = blankToNull(report.bootId());
        boolean rebooted = reportedBoot != null && this.bootId != null && !this.bootId.equals(reportedBoot);

        if (rebooted){
            bootCount++;
            lastBootDetectedAt = now;
        }

        if (reportedMachine != null){
            this.machineId = reportedMachine;
        }

        this.bootId = keep(this.bootId,reportedBoot);
        this.hostname = keep(this.hostname,report.hostname());
        this.osName = keep(this.osName, report.osName());
        if (report.osFamily() != null && report.osFamily() != OsFamily.UNKNOWN){
            this.osFamily = report.osFamily();
        }else if (blankToNull(report.osName())!=null){
            this.osFamily = OsFamily.detect(report.osName());
        }
        this.osVersion = keep(this.osVersion,report.osVersion());
        this.kernel = keep(this.kernel,report.kernel());
        if (report.architecture() != null && report.architecture() != CpuArchitecture.UNKNOWN){
            this.architecture = report.architecture();
        }
        this.cpuCores = keep(this.cpuCores,report.cpuCores());
        this.memoryMb = keep(this.memoryMb,report.memoryMb());
        this.hardwareVendor = keep(this.hardwareVendor, report.hardwareVendor());
        this.hardwareModel = keep(this.hardwareModel, report.hardwareModel());
        this.firmwareVersion = keep(this.firmwareVersion, report.firmwareVersion());
        this.firmwareDate = keep(this.firmwareDate, report.firmwareDate());
        this.agentVersion = keep(this.agentVersion, report.agentVersion());
        this.timeZone = keep(this.timeZone, report.timeZone());
        this.lastIpAddress = remoteIp;
        if (clockSkewMs != null){
            this.clockSkewMs = clockSkewMs;
        }
        if (firstSeenAt == null){
            firstSeenAt = now;
        }
        this.lastSeenAt = now;
        this.connectionState = NodeConnectionState.ONLINE;
        return new HeartbeatOutcome(camOnline,rebooted);
    }
    public boolean markOffline(){
        if (connectionState != NodeConnectionState.ONLINE){
            return false;
        }
        connectionState = NodeConnectionState.OFFLINE;
        return true;
    }
    static String normalizeMachineId(String machineId){
        String value = blankToNull(machineId);
        return value == null ? null : value.toLowerCase(Locale.ROOT);
    }

    private static String blankToNull(String value){
        if (value == null){
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
    private static <T>T keep(T current, T reported){
        if (reported instanceof String s){
            String value = blankToNull(s);
            @SuppressWarnings("unchecked")
            T result = value == null ? current : (T) value;
            return  result;
        }
        return reported != null ? reported : current;
    }

    public record HeartbeatOutcome(boolean cameOnline, boolean rebooted){

    }

}
