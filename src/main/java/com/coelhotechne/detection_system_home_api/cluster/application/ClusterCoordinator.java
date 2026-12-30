package com.coelhotechne.detection_system_home_api.cluster.application;

import com.coelhotechne.detection_system_home_api.cluster.config.CloudEnvironment;
import com.coelhotechne.detection_system_home_api.cluster.config.ClusterProperties;
import com.coelhotechne.detection_system_home_api.cluster.domain.ServerClusterNode;
import com.coelhotechne.detection_system_home_api.cluster.domain.enums.NodeStatus;
import com.coelhotechne.detection_system_home_api.cluster.infrastructure.ServerNodeRepository;
import com.coelhotechne.detection_system_home_api.globalClass.host.RuntimeHost;
import jakarta.annotation.PreDestroy;
import lombok.extern.log4j.Log4j2;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.InetAddress;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ScheduledFuture;

@Log4j2
@Service
public class ClusterCoordinator {

    private final Clock clock;
    private final RuntimeHost host;
    private final String appVersion;
    private final CloudEnvironment cloud;
    private final TransactionTemplate tx;
    private final TaskScheduler scheduler;
    private final ClusterProperties properties;
    private final ServerNodeRepository repository;



    private volatile ScheduledFuture<?> heartbeatTask;
    private volatile Instant lastSuccessfulHeartbeat;

    public ClusterCoordinator(ServerNodeRepository repository,
                              ClusterProperties properties,
                              TaskScheduler scheduler,
                              PlatformTransactionManager transactionManager,
                              Clock clock,
                              CloudEnvironment cloud){
        this.repository = repository;
        this.properties = properties;
        this.scheduler = scheduler;
        this.tx = new TransactionTemplate(transactionManager);
        this.clock = clock;
        this.cloud = cloud != null ? cloud : CloudEnvironment.UNKNOWN;
        this.host = RuntimeHost.current();
        String version = ClusterCoordinator.class.getPackage().getImplementationVersion();
        this.appVersion = version !=null ? version : "dev";
    }
    @EventListener(ApplicationReadyEvent.class)
    public void start(){
        if (!properties.isEnabled()){
            log.info("Cluster disabled (cluster.enabled=false): running as a single instance");
            return;
        }
        heartbeat();
        heartbeatTask = scheduler.scheduleWithFixedDelay(this::heartbeat, properties.heartbeatInterval());
        log.info("Cluster node '{}' started (heartbeat {}, timeout {}) on {} {} region={} zone={} instance={}",
                properties.nodeId(), properties.heartbeatInterval(), properties.nodeTimeout(),
                cloud.provider(), cloud.runtime(), cloud.region(), cloud.zone(), cloud.instanceId());
    }

    void heartbeat(){
        try {
            tx.executeWithoutResult(s->{
                Instant now = clock.instant();
                ServerClusterNode self = repository.findById(properties.nodeId()).orElse(null);
                if (self == null){
                    ServerClusterNode created = new ServerClusterNode(properties.nodeId(),host.hostname(),now);
                    created.describe(cloud,host,appVersion);
                    repository.save(created);
                }else if (self.getStatus() != NodeStatus.UP){
                    self.restart(host.hostname(),now);
                    self.describe(cloud,host,appVersion);
                }else {
                    self.heartbeat(now);
                    self.describe(cloud,host,appVersion);
                }
                int stale = repository.markStale(now.minus(properties.nodeTimeout()),NodeStatus.UP,NodeStatus.DOWN);
                if (stale>0){
                    log.warn("Cluster: {} node(s) without heartbeat for {} marked DOWN", stale, properties.nodeTimeout());
                }
                int purged = repository.deleteGone(now.minus(properties.nodeRetention()), EnumSet.of(NodeStatus.LEFT,NodeStatus.DOWN));
                if (purged > 0){
                    log.info("Cluster: {} node(s) gone for more than {} removed", purged, properties.nodeRetention());
                }
            });
            lastSuccessfulHeartbeat = clock.instant();
        }catch (RuntimeException ex){
            log.warn("Cluster heartbeat of node '{}' failed: {}",properties.nodeId(),ex.getMessage());
        }
    }
    @PreDestroy
    public void stop(){
        if (!properties.isEnabled()){
            return;
        }
        ScheduledFuture<?>task = heartbeatTask;
        if (task != null){
            task.cancel(false);
        }
        try {
            tx.executeWithoutResult(s-> repository.findById(properties.nodeId())
                    .ifPresent(node -> node.leave(clock.instant())));
            log.info("Cluster node '{}' left the cluster",properties.nodeId());
        }catch (RuntimeException ex){
            log.warn("Could not mark node '{}' as LEFT: {}",properties.nodeId(),ex.getMessage());
        }
    }
    public List<ServerClusterNode>activeNodes(){
        return tx.execute(s->repository.findByStatusOrderByNodeId(NodeStatus.UP));
    }
    public List<ServerClusterNode>allNodes(){
        return tx.execute(s->repository.findAllByOrderByNodeId());
    }
    public Optional<ServerClusterNode>self(){
        return tx.execute(s->repository.findById(properties.nodeId()));
    }
    public boolean isEnabled(){return properties.isEnabled();}

    public CloudEnvironment cloud(){
        return cloud;
    }
    public String nodeId(){
        return properties.nodeId();
    }
    public boolean isHeartbeatStale(){
        Instant last = lastSuccessfulHeartbeat;
        return last == null || last.isBefore(clock.instant().minus(properties.nodeTimeout()));
    }
    public Instant lastSuccessfulHeartbeat(){
        return lastSuccessfulHeartbeat;
    }

    private static String hostname(){
        try {
            return InetAddress.getLocalHost().getHostName();
        }catch (Exception ex){
            return "unknown";
        }
    }
}
