package com.coelhotechne.detection_system.watchActuator.domain;

import com.coelhotechne.detection_system.batterysupply.domain.PowerSupply;
import com.coelhotechne.detection_system.device.domain.Device;
import com.coelhotechne.detection_system.watchActuator.domain.enums.SmartWatchClass;
import com.coelhotechne.detection_system.watchActuator.domain.enums.WatchCapability;
import com.coelhotechne.detection_system.watchActuator.domain.enums.WatchConnectivity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.DynamicUpdate;

import java.time.Instant;
import java.util.*;


@Entity
@Getter
@Setter
@DynamicUpdate
@NoArgsConstructor
@Table(name = "smart_watch_actuator", indexes = {@Index(
        name = "idx_smart_watch_actuator_controller",
        columnList = "controller_node_uuid"
),
        @Index(name = "idx_smart_watch_actuator_class",
                columnList = "device_class")
}
)
@PrimaryKeyJoinColumn(name = "uuid")
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
public class SmartWatchActuator extends Device {

    public static final String DEVICE_TYPE = "SMART_WATCH_ACTUATOR";
    public static final int NAME_MAX =  60;
    public static final int SERIAL_MAX = 100;

    @Setter(AccessLevel.NONE)
    @Column(name = "serial_number", unique = true, length = SERIAL_MAX)
    private String serialNumber;
    // Classificação do dispositivo
    @Enumerated(EnumType.STRING)
    @Column(name = "device_class", nullable = false, length = 20)
    private SmartWatchClass deviceClass;

    // Fabricante e hardware
    @Column(name = "manufacturer", length = 80)
    private String manufacturer;

    @Column(name = "model", length = 100)
    private String model;

    @Column(name = "firmware_version", length = 40)
    private String firmwareVersion;

    @Column(name = "hardware_revision", length = 30)
    private String hardwareRevision;

    // Bateria
    @Embedded
    private PowerSupply powerSupply;
    @Column(name = "battery_level")
    private Integer batteryLevel;


    // Conectividade
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(
            name = "smart_watch_connectivity",
            joinColumns = @JoinColumn(name = "watch_uuid")
    )
    @Enumerated(EnumType.STRING)
    @Column(name = "connection_type", nullable = false, length = 20)
    private Set<WatchConnectivity> connectivity = new HashSet<>();

    // Capacidades de hardware
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(
            name = "smart_watch_capability",
            joinColumns = @JoinColumn(name = "watch_uuid")
    )
    @Enumerated(EnumType.STRING)
    @Column(name = "capability", nullable = false, length = 40)
    private Set<WatchCapability> capabilities = new HashSet<>();

    // Configuração de transmissão
    @Column(name = "sampling_interval_ms")
    private Integer samplingIntervalMs;

    @Column(name = "data_protocol_version", length = 20)
    private String dataProtocolVersion;

    // Controle de integração
    @Column(name = "raw_data_supported", nullable = false)
    private boolean rawDataSupported = false;

    @Setter(AccessLevel.NONE)
    @Column(name = "controller_node_uuid")
    private UUID controllerNodeId;

    @Setter(AccessLevel.NONE)
    @Column(name = "coupled_at")
    private Instant coupledAt;

    public void coupleTo(UUID controllerNodeId,Instant now){
        Objects.requireNonNull(controllerNodeId,"controllerNodeId is required");
        if (!controllerNodeId.equals(this.controllerNodeId)){
            this.controllerNodeId = controllerNodeId;
            this.coupledAt = Objects.requireNonNull(now,"now is required");
        }
    }

    public void decouple(){
        this.controllerNodeId = null;
        this.coupledAt =null;
    }

    public boolean isCoupledTo(UUID nodeId){
        return nodeId!=null && nodeId.equals(controllerNodeId);
    }
    public void assignSerialNumber(String serialNumber){
        if (this.serialNumber != null){
            throw new IllegalArgumentException("serial_number cannot be changed after registration");
        }
        this.serialNumber = normalizeSerial(serialNumber);
    }
    public void rename(String deviceName){
        String name = Objects.requireNonNull(deviceName,"deviceName is required").trim();
        if (name.isEmpty() || name.length() > NAME_MAX){
            throw new IllegalArgumentException("deviceName must have 1.."+NAME_MAX+" characters");
        }
        setDeviceName(name);
        setDeviceType(DEVICE_TYPE);
    }

    public boolean isActive(){
        return Boolean.TRUE.equals(getStatus());
    }

    public static String normalizeSerial(String serialNumber){
        String serial = Objects.requireNonNull(serialNumber,"serialNumber is required").trim().toUpperCase(Locale.ROOT);
        if (serial.isEmpty() || serial.length() > SERIAL_MAX){
            throw new IllegalArgumentException("serialNumber must have 1.."+SERIAL_MAX+" characters");
        }
        return serial;
    }
}
