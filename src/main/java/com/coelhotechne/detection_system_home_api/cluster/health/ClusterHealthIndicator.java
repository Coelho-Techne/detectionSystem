package com.coelhotechne.detection_system_home_api.cluster.health;

import com.coelhotechne.detection_system_home_api.cluster.application.ClusterCoordinator;
import com.coelhotechne.detection_system_home_api.cluster.config.CloudEnvironment;
import com.coelhotechne.detection_system_home_api.cluster.domain.ServerClusterNode;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Component("cluster")
public class ClusterHealthIndicator implements HealthIndicator {
    private final ClusterCoordinator coordinator;
    public ClusterHealthIndicator(ClusterCoordinator coordinator){
        this.coordinator = coordinator;
    }
    @Override
    public @Nullable Health health() {
        CloudEnvironment cloud = coordinator.cloud();
        if (!coordinator.isEnabled()){
            return Health.up().withDetail("mode","single-instance")
                    .withDetail("cloud_provider",String.valueOf(cloud.provider()))
                    .withDetail("runtime",String.valueOf(cloud.runtime()))
                    .build();
        }
        if (coordinator.isHeartbeatStale()){
            return Health.down().withDetail("node_id",coordinator.nodeId())
                    .withDetail("last_heartbeat",String.valueOf(coordinator.lastSuccessfulHeartbeat()))
                    .build();
        }
        List<ServerClusterNode>active = coordinator.activeNodes();
        List<String>nodes = active.stream().map(ServerClusterNode::getNodeId).toList();
        Map<String, Long> zones = active.stream().collect(Collectors.groupingBy(
                n -> n.getZone() == null ? "unknown" : n.getZone(), TreeMap::new, Collectors.counting()));
        return Health.up()
                .withDetail("node_id",coordinator.nodeId())
                .withDetail("cloud_provider", String.valueOf(cloud.provider()))
                .withDetail("runtime", String.valueOf(cloud.runtime()))
                .withDetail("region", String.valueOf(cloud.region()))
                .withDetail("zone", String.valueOf(cloud.zone()))
                .withDetail("active_nodes",nodes)
                .withDetail("active_nodes_by_zone", zones)
                .withDetail("size",nodes.size())
                .build();
    }
}
