package com.coelhotechne.detection_system_home_api.alert.application;

import com.coelhotechne.detection_system_home_api.detection.event.DetectionRecordedEvent;
import com.coelhotechne.detection_system_home_api.sensor.domain.Sensor;
import com.coelhotechne.detection_system_home_api.sensor.event.SensorPowerSupplyEvent;
import com.coelhotechne.detection_system_home_api.sensor.event.SensorStatusEvent;
import com.coelhotechne.detection_system_home_api.sensor.infrastructure.SensorRepository;
import com.coelhotechne.detection_system_home_api.sentinelRegistry.event.DroneFlightEventRecorded;
import com.coelhotechne.detection_system_home_api.serverCoupling.event.SystemNodeConnectivityEvent;
import com.coelhotechne.detection_system_home_api.telemetry.event.TelemetryThresholdEvent;
import com.coelhotechne.detection_system_home_api.watchActuator.event.WatchEventRecorded;
import com.coelhotechne.detection_system_home_api.zone.domain.Zone;
import com.coelhotechne.detection_system_home_api.zone.domain.enums.ZoneType;
import com.coelhotechne.detection_system_home_api.zone.infrastructure.ZoneRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class AlertRuleEngine {

    private final AlertWriter writer;
    private final ZoneRepository zoneRepository;
    private final SensorRepository sensorRepository;
    private final ZoneArmingPolicy armingPolicy;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT,fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onDetection(DetectionRecordedEvent event){
        ZoneType zoneType = Optional.ofNullable(event.zoneId())
                .flatMap(zoneRepository::findById)
                .map(Zone::getZoneType)
                .orElse(null);
        boolean armed = armingPolicy.isArmed(event.zoneId(),event.detectedAt());
        writer.apply(AlertRules.forDetection(event,zoneType,armed));
    }
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT,fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onSensorStatus(SensorStatusEvent event){
        Optional<Sensor> sensor = sensorRepository.findById(event.sensorId());
        writer.apply(AlertRules.forSensorStatus(event,
                sensor.map(Sensor::getSensorNiche).orElse(null),
                sensor.map(AlertRuleEngine::zoneIdOf).orElse(null)));
    }
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT,fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onPowerSupply(SensorPowerSupplyEvent event){
        UUID zoneId=sensorRepository.findById(event.sensorId()).map(AlertRuleEngine::zoneIdOf).orElse(null);
        writer.apply(AlertRules.forPower(event,zoneId));
    }
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT,fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public  void onThreshold(TelemetryThresholdEvent event){
        writer.apply(AlertRules.forThreshold(event));
    }
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT,fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onDroneEvent(DroneFlightEventRecorded event){
        writer.apply(AlertRules.forDroneEvent(event));
    }
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT,fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onSystemNodeConnectivity(SystemNodeConnectivityEvent event){
        writer.apply(AlertRules.forSystemNode(event));
    }
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT,fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void onWatchEvent(WatchEventRecorded event){
        writer.apply(WatchAlertRules.forWatchEvent(event));
    }
    private static UUID zoneIdOf(Sensor sensor){
        return sensor.getZone() == null ? null: sensor.getZone().getUuid();
    }
}
