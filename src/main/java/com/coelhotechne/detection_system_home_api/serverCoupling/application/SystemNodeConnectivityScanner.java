package com.coelhotechne.detection_system_home_api.serverCoupling.application;

import com.coelhotechne.detection_system_home_api.cluster.application.ClusterLockService;
import com.coelhotechne.detection_system_home_api.serverCoupling.config.SystemNodeProperties;
import com.coelhotechne.detection_system_home_api.serverCoupling.domain.SystemNode;
import com.coelhotechne.detection_system_home_api.serverCoupling.domain.enums.NodeConnectionState;
import com.coelhotechne.detection_system_home_api.serverCoupling.event.SystemNodeConnectivityEvent;
import com.coelhotechne.detection_system_home_api.serverCoupling.infrastructure.SystemNodeRepository;
import lombok.extern.log4j.Log4j2;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Log4j2
@Component
public class SystemNodeConnectivityScanner {
    static final String LOCK = "system-node-offline-scan";

    private final Clock clock;
    private final TransactionTemplate template;
    private final ClusterLockService lockService;
    private final SystemNodeProperties properties;
    private final SystemNodeRepository repository;
    private final ApplicationEventPublisher eventPublisher;

    public SystemNodeConnectivityScanner(
            Clock clock,
            SystemNodeProperties properties,
            SystemNodeRepository repository,
            TransactionTemplate template,
            ApplicationEventPublisher eventPublisher,
            ClusterLockService lockService
    ){
        this.clock = clock;
        this.template = template;
        this.lockService=lockService;
        this.properties = properties;
        this.repository = repository;
        this.eventPublisher = eventPublisher;
    }
    @Scheduled(fixedDelayString = "${system-node.scan-interval-ms:30000}",
            initialDelayString ="${system-node-scan-interval-ms:30000}")
    public void scan(){
        lockService.runExclusively(LOCK, Duration.ofMinutes(2),Duration.ofSeconds(20),this::sweep);
    }

    int sweep(){
        Instant now = clock.instant();
        Instant threshold = now.minus(properties.offlineAfter());
        List<UUID> stale = template.execute(s-> repository.findStaleOnline(threshold, NodeConnectionState.ONLINE));
        int marked = 0;
        for (UUID nodeId : stale == null ? List.<UUID>of() : stale){
            try {
                Boolean changed = template.execute(s-> markOne(nodeId,threshold,now));
                if (Boolean.TRUE.equals(changed)){
                    marked++;
                }
            }catch (OptimisticLockingFailureException ex){
                log.debug("System node {} changed during offline sweep; skipped",nodeId);
            }catch (RuntimeException ex){
                log.warn("Failed to mark system node {} offline",nodeId,ex);
            }
        }
        if (marked>0){
            log.info("Offline sweep : {} system node(s) without heartbeat since {} marked OFFLINE",marked,threshold);
        }
        return marked;
    }

    private boolean markOne(UUID nodeId,Instant threshold, Instant now){
        SystemNode node = repository.findById(nodeId).orElse(null);
        if (node == null || node.getLastSeenAt() == null || !node.getLastSeenAt().isBefore(threshold)|| !node.markOffline()){
            return false;
        }
        log.warn("System node {} is OFFLINE (last heartbeat {})",node.getNodeIdentifier(),node.getLastSeenAt());
        eventPublisher.publishEvent(new SystemNodeConnectivityEvent(node.getUuid(),node.getNodeIdentifier(),node.getNodeRole(),false,now));
        return true;
    }

}
