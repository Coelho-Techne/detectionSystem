package com.coelhotechne.detection_system_home_api.sensor.application.homologation;


import com.coelhotechne.detection_system_home_api.cluster.application.ClusterLockService;
import com.coelhotechne.detection_system_home_api.sensor.domain.homologation.enums.SensorHomologationStatus;
import com.coelhotechne.detection_system_home_api.sensor.infrastructure.SensorRepository;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Component
@Log4j2
public class SensorSelfTestTimeoutScanner {

    private final Clock clock;
    private final Duration timeout;
    private final SensorRepository repository;
    private final Duration lockAtLeastFor;
    private final ClusterLockService lockService;
    private final SensorHomologationService homologationService;

    public SensorSelfTestTimeoutScanner(SensorRepository repository,
                                        SensorHomologationService homologationService,
                                        @Value("${sensor.homologation.self-test-timeout:60s}")Duration timeout,
                                        ClusterLockService lockService,
                                        Clock clock,
                                        @Value("${sensor.homologation.scan-interval-ms:15000}") long scanIntervalMs){
        this.timeout = timeout;
        this.repository=repository;
        this.homologationService=homologationService;
        this.lockService = lockService;
        this.clock = clock;
        this.lockAtLeastFor = Duration.ofMillis(scanIntervalMs*8/10);
    }
    @Scheduled(fixedDelayString = "${sensor.homologation.scan-interval-ms:15000}")
    public void expireOverdueSelfTests(){
        lockService.runExclusively("sensor-selftest-timeout-scan",Duration.ofMinutes(5),lockAtLeastFor,this::sweep);
    }

     void sweep(){
        Instant now = clock.instant();
        List<UUID> overdue =repository
                .findOverdueSelfTestIds(SensorHomologationStatus.AWAITING_RESPONSE,now.minus(timeout));
        int expired = 0;

        for(UUID sensorId:overdue){
            try {
                if (homologationService.expireIfOverdue(sensorId, timeout, now)){
                    expired++;
                }
            }catch (ObjectOptimisticLockingFailureException e){
                log.debug("Self-test of sensor {} changed concurrently (ack likely won); skipping"
                        ,sensorId);
            }catch (RuntimeException e){
                log.warn("Failed to expire self-test of sensor: {}",sensorId,e);
            }
        }
        if (expired > 0) {
            log.info("Self-test timeout sweep: {} sensor(s) expired", expired);
        }
    }
}
