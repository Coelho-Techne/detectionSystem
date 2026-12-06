package com.coelhotechne.detection_system.watchActuator.domain;

import com.coelhotechne.detection_system.batterysupply.domain.PowerSupply;
import com.coelhotechne.detection_system.device.domain.Device;
import com.coelhotechne.detection_system.watchActuator.domain.enums.SmartWatchClass;
import com.coelhotechne.detection_system.watchActuator.domain.enums.WatchCapability;
import com.coelhotechne.detection_system.watchActuator.domain.enums.WatchConnectivity;
import jakarta.persistence.*;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;

import java.util.HashSet;
import java.util.Set;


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
    @Enumerated(EnumType.STRING)
    @Column(name = "power_supply")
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
}
