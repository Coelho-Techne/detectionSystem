package com.coelhotechne.detection_system_home_api.detection.domain;

import com.coelhotechne.detection_system_home_api.detection.domain.enums.DetectionDeviceType;
import com.coelhotechne.detection_system_home_api.detection.domain.enums.DetectionGasType;
import com.coelhotechne.detection_system_home_api.detection.domain.enums.DetectionType;
import com.coelhotechne.detection_system_home_api.sensor.domain.enums.SensorNiche;
import com.coelhotechne.detection_system_home_api.sensor.domain.Sensor;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "sensor_detection",
        indexes = @Index(name = "idx_sensor_detection_sensor", columnList = "sensor_id"))
public class SensorDetection extends Detection{

    public static final int UNIT_MAX = 16;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sensor_id", nullable = false, updatable = false)
    private Sensor sensor;

    /** Leitura que disparou a detecção (contrato v2, D12). Ex.: 850. */
    @Column(name = "measured_value", precision = 18, scale = 6, updatable = false)
    private BigDecimal measuredValue;

    /** Unidade da leitura. Ex.: {@code ppm}. */
    @Column(name = "measured_unit", length = UNIT_MAX, updatable = false)
    private String measuredUnit;

    @Enumerated(EnumType.STRING)
    @Column(name = "gas_type",length = 40,updatable = false)
    private DetectionGasType gasType;

    protected SensorDetection(){
    }

    public SensorDetection(
            UUID sourceEventId,
            Sensor sensor,
            DetectionType detectionType,
            String unmappedType,
            Instant detectedAt,
            Instant receivedAt,
            BigDecimal confidence,
            BigDecimal measuredValue,
            String measuredUnit,
            String description
    ) {
        this(sourceEventId, sensor, detectionType, unmappedType, detectedAt, receivedAt, confidence,
                measuredValue, measuredUnit, description, null);
    }

    public SensorDetection(
            UUID sourceEventId,
            Sensor sensor,
            DetectionType detectionType,
            String unmappedType,
            Instant detectedAt,
            Instant receivedAt,
            BigDecimal confidence,
            BigDecimal measuredValue,
            String measuredUnit,
            String description,
            DetectionGasType gasType
    ){
        super(sourceEventId,
                DetectionDeviceType.SENSOR,
                detectionType,
                unmappedType,
                Objects.requireNonNull(sensor, "Sensor is required").getZone(),
                detectedAt,
                receivedAt,
                confidence,
                description,
                sensor.hasApprovedHomologation());
        if (!DetectionTypeRules.allowsSensor(sensor.getSensorNiche(),detectionType)){
            throw new IllegalArgumentException(
                    "Detection type %s is not allowed for sensor niche %s"
                            .formatted(detectionType,sensor.getSensorNiche()));
        }
        if (gasType!=null){
            if (sensor.getSensorNiche()!=SensorNiche.GAS){
                throw new IllegalArgumentException("Gas %s reported by sensor niche %s; only GAS sensors carry GAS"
                        .formatted(gasType,sensor.getSensorNiche()));
            }
            if (gasType.detectionType()!=detectionType){
                throw new IllegalArgumentException("Gas %s implies %s, but detection type is %s"
                        .formatted(gasType,gasType.detectionType(),detectionType));
            }
        }

        this.sensor=sensor;
        this.measuredValue=measuredValue;
        this.measuredUnit=measuredValue == null ? null : truncate(measuredUnit,UNIT_MAX);
        this.gasType=gasType;
    }

    public Sensor getSensor(){
        return sensor;
    }

    public BigDecimal getMeasuredValue(){
        return measuredValue;
    }

    public String getMeasuredUnit(){return measuredUnit;}
    public DetectionGasType getGasType(){return gasType;}

    @Override
    public UUID getSourceId(){
        return sensor == null ? null : sensor.getUuid();
    }

}
