package com.coelhotechne.detection_system_home_api.alert.application;

import com.coelhotechne.detection_system_home_api.alert.config.AlertEscalationProperties;
import com.coelhotechne.detection_system_home_api.alert.domain.Alert;
import com.coelhotechne.detection_system_home_api.alert.domain.AlertEscalation;
import com.coelhotechne.detection_system_home_api.alert.domain.enums.AlertStatus;
import com.coelhotechne.detection_system_home_api.alert.domain.enums.Severity;
import com.coelhotechne.detection_system_home_api.alert.event.AlertChangedEvent;
import com.coelhotechne.detection_system_home_api.alert.infrastructure.AlertEscalationRepository;
import com.coelhotechne.detection_system_home_api.alert.infrastructure.AlertRepository;
import com.coelhotechne.detection_system_home_api.cluster.application.ClusterLockService;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Log4j2
@Component
@RequiredArgsConstructor
public class AlertEscalationJob {
    private static final int BATCH = 200;


    private final Clock clock;
    private final TransactionTemplate template;
    private final ClusterLockService lockService;
    private final AlertRepository alertRepository;
    private final AlertEscalationProperties properties;
    private final ApplicationEventPublisher eventPublisher;
    private final AlertEscalationRepository escalationRepository;

    @Scheduled(fixedDelayString = "${alert.escalation.scan-interval-ms:30000}",initialDelayString = "${alert.escalation.scan-interval-ms:30000}")
    public void  scan(){
        if (properties.enabled()){
            lockService.runExclusively("alert-escalation", Duration.ofMinutes(5),Duration.ofSeconds(20),this::sweep);
        }
    }

    public int sweep(){
        Instant now = clock.instant();
        List<Severity>severities = Arrays.stream(Severity.values())
                .filter(s-> s.isAtLeast(properties.minSeverity())).toList();
        List<UUID> due = template.execute(s-> {escalationRepository.deleteOlderThan(now.minus(properties.maxAge().multipliedBy(2)));
        return  escalationRepository.findDue(AlertStatus.TRIGGERED,
                severities,now.minus(properties.maxAge()), now.minus(properties.after()),
                now.minus(properties.repeatEvery()),properties.maxLevel(),Limit.of(BATCH));
        });
        int escalated = 0;
        for (UUID alertId : due == null ? List.<UUID>of():due){
            try {
                if (Boolean.TRUE.equals(template.execute(s -> escalate(alertId,now)))){
                    escalated++;
                }
            }catch (RuntimeException ex){
                log.warn("Failed to escalate alert {}",alertId,ex);
            }
        }
        return escalated;
    }

    private boolean escalate(UUID alertId, Instant now){
        Alert alert = alertRepository.findById(alertId).orElse(null);
        if (alert == null || alert.getStatus() != AlertStatus.TRIGGERED){
            return false;
        }
        AlertEscalation escalation = escalationRepository.findById(alertId).orElseGet(()-> new AlertEscalation(alertId));
        int level = escalation.escalate(now);
        escalationRepository.save(escalation);
        log.warn("Alert {} ({}) unattended: escalation {}/{}",alertId,alert.getSeverity(),level,properties.maxLevel());
        eventPublisher.publishEvent(new AlertChangedEvent(alertId, AlertChangedEvent.Change.ESCALATED,alert.getStatus(),
                alert.getSeverity(),
                alert.getZone() == null ? null : alert.getZone().getUuid()));
        return true;
    }
}
