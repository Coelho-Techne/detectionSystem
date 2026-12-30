package com.coelhotechne.detection_system_home_api.serverCoupling.application;


import com.coelhotechne.detection_system_home_api.serverCoupling.api.dto.NodeHeartbeatRequest;
import com.coelhotechne.detection_system_home_api.serverCoupling.api.dto.NodeHeartbeatResponse;
import com.coelhotechne.detection_system_home_api.serverCoupling.api.dto.SystemNodeResponse;
import com.coelhotechne.detection_system_home_api.serverCoupling.config.SystemNodeProperties;
import com.coelhotechne.detection_system_home_api.serverCoupling.domain.SystemNode;
import com.coelhotechne.detection_system_home_api.serverCoupling.event.SystemNodeConnectivityEvent;
import com.coelhotechne.detection_system_home_api.serverCoupling.exceptions.SystemNodeNotFoundException;
import com.coelhotechne.detection_system_home_api.serverCoupling.infrastructure.SystemNodeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

@Log4j2
@Service
@RequiredArgsConstructor
public class NodeLinkService {
    private final Clock clock;
    private final SystemNodeProperties properties;
    private final SystemNodeRepository repository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public NodeHeartbeatResponse heartbeat(SystemNodePrincipal principal, NodeHeartbeatRequest request,String remoteIp){
        SystemNode node = repository.findById(principal.nodeId()).orElseThrow(()-> new SystemNodeNotFoundException(principal.nodeId()));
        Instant now = clock.instant();
        Long skew = request.nodeTime() == null ? null : Duration.between(now,request.nodeTime()).toMillis();
        SystemNode.HeartbeatOutcome outcome = node.heartbeat(request.toReport(),remoteIp,skew,now);

        boolean skewWarning = skew != null && Math.abs(skew) > properties.maxClockSkew().toMillis();
        if (skewWarning){
            log.warn("System node {} clock is off by {} ms",node.getNodeIdentifier(),skew);
        }
        if (outcome.rebooted()){
            log.info("System node {} rebooted (boot #{})",node.getNodeIdentifier(),node.getBootCount());
        }
        if (outcome.cameOnline()){
            log.info("System node {} is ONLINE ({} {})",node.getNodeIdentifier(),node.getOsFamily(),node.getOsVersion());
            eventPublisher.publishEvent(new SystemNodeConnectivityEvent(
                    node.getUuid(),
                    node.getNodeIdentifier(),
                    node.getNodeRole(),
                    true,
                    now
            ));
        }

        return new NodeHeartbeatResponse(
                node.getUuid(),
                node.getNodeIdentifier(),
                node.getNodeRole(),
                node.getOsFamily(),
                node.getArchitecture(),
                now,
                properties.heartbeatInterval().toSeconds(),
                skew,
                skewWarning,
                outcome.rebooted()
        );
    }
    @Transactional(readOnly = true)
    public SystemNodeResponse me(SystemNodePrincipal principal){
        return repository.findById(principal.nodeId())
                .map(n -> SystemNodeResponse.of(n,LocalDate.now()))
                .orElseThrow(()-> new SystemNodeNotFoundException(principal.nodeId()));
    }
}
