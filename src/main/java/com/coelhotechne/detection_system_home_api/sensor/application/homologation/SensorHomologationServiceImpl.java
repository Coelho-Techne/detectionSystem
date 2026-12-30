package com.coelhotechne.detection_system_home_api.sensor.application.homologation;

import com.coelhotechne.detection_system_home_api.sensor.application.SensorService;
import com.coelhotechne.detection_system_home_api.sensor.domain.Sensor;
import com.coelhotechne.detection_system_home_api.sensor.domain.enums.SensorStatus;
import com.coelhotechne.detection_system_home_api.sensor.domain.homologation.SensorHomologationRecord;
import com.coelhotechne.detection_system_home_api.sensor.exceptions.SensorCommandDeliveryException;
import com.coelhotechne.detection_system_home_api.sensor.exceptions.SensorHomologationNotEligibleException;
import com.coelhotechne.detection_system_home_api.sensor.exceptions.SensorWithoutAccessKey;
import com.coelhotechne.detection_system_home_api.sensor.infrastructure.SensorRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Log4j2
@Service
@RequiredArgsConstructor
public class SensorHomologationServiceImpl implements SensorHomologationService{
    private final SensorRepository repository;
    private final SensorSelfTestPublisher publisher;
    private final SensorService service;
    private final TransactionTemplate template;
    private final Clock clock;

    private record Started(SensorSelfTestRequest request, SensorHomologationRecord homologationRecord){

    }

    @Override
    @Transactional(readOnly = true)
    public SensorHomologationRecord getHomologation(UUID sensorId) {
        return service.requireSensor(sensorId).getHomologation();
    }

    @Override
    public SensorHomologationRecord requestSelfTest(UUID sensorId) {
    UUID requestId = UUID.randomUUID();

    Started started = template.execute(status -> {
        Sensor sensor = service.requireSensor(sensorId);
        requireEligibleForTest(sensor);
        transition(sensorId, ()-> sensor.getHomologation().startTest(requestId,now()));
        return new Started(new SensorSelfTestRequest(sensor.getUuid(),
                sensor.getZone().getName(),
                sensor.getName(),
                requestId),
                sensor.getHomologation());
    });
    try {
    publisher.publish(started.request());
    }catch (SensorCommandDeliveryException e){
        try {
            template.executeWithoutResult(status -> repository
                    .findById(sensorId)
                    .ifPresent(s -> s.getHomologation().abortTest(requestId)));

        }catch (RuntimeException abortFailure){
            e.addSuppressed(abortFailure);
        }
        throw  e;
    }
    log.info("Self-test {} dispatched to sensor {}", requestId, sensorId);
    return started.homologationRecord();
    }

    @Override
    @Transactional
    public SensorHomologationRecord cancelSelfTest(UUID sensorId, String cancelledBy) {
        Sensor sensor = service.requireSensor(sensorId);
        if (!sensor.getHomologation().cancelPendingTest()){
            throw new SensorHomologationNotEligibleException(sensorId,
                    "No self-test in progress (status :"+sensor.getHomologation().getStatus()+" )");
        }
        log.info("Self-test of sensor {} cancelled by {}",sensorId,cancelledBy);
        return sensor.getHomologation();
    }

    @Override
    @Transactional
    public SensorHomologationRecord approve(UUID sensorId, String approvedBy){
    Sensor sensor = service.requireSensor(sensorId);
    transition(sensorId,() -> sensor.getHomologation().approve(approvedBy,now()));
    log.info("Sensor {} homologation approved by: {}", sensorId, approvedBy);
        return sensor.getHomologation();
    }

    @Override
    @Transactional
    public SensorHomologationRecord reject(UUID sensorId, String rejectedBy, String reason) {
        Sensor sensor = service.requireSensor(sensorId);
        transition(sensorId,() -> sensor.getHomologation().reject(rejectedBy,reason,now()));
        log.info("Sensor {} homologation rejected by: {}", sensorId, rejectedBy);
        return sensor.getHomologation();
    }

    @Override
    @Transactional
    public SensorHomologationRecord reopen(UUID sensorId, String reopenedBy) {
        Sensor sensor = service.requireSensor(sensorId);
        SensorHomologationRecord record = sensor.getHomologation();
        var previous = record.getStatus();
        transition(sensorId,record::reopen);
        log.info("Sensor {} homologation reopened by {} (was {})", sensorId, reopenedBy, previous);
        return record;
    }

    @Override
    @Transactional
    public boolean expireIfOverdue(UUID sensorId, Duration timeout, Instant now) {
        return repository.findById(sensorId)
                .map(sensor -> sensor.getHomologation().expireIfOverdue(now, timeout))
                .orElse(false);
    }

    private void requireEligibleForTest(Sensor sensor) {
        if (sensor.getAccessKey() == null){
            throw new SensorWithoutAccessKey(sensor.getUuid()
                    ,"Sensor has no access key issued (POST /api/v1/sensor/{%s}/access-key)".formatted(sensor.getUuid()));
        }if (sensor.getSensorStatus() == SensorStatus.MAINTENANCE_REQUIRED){
            throw new SensorHomologationNotEligibleException(sensor.getUuid(), "Sensor is under maintenance");
        }
    }
    private void transition(UUID sensorId, Runnable runnable) {
    try {
        runnable.run();
    }catch (IllegalStateException e){
        throw new SensorHomologationNotEligibleException(sensorId,e.getMessage());
    }
    }

    private Instant now(){
        return clock.instant();
    }
}
