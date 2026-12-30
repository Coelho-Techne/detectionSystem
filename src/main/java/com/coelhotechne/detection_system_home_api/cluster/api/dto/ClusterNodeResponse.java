package com.coelhotechne.detection_system_home_api.cluster.api.dto;

import com.coelhotechne.detection_system_home_api.cluster.domain.ServerClusterNode;
import com.coelhotechne.detection_system_home_api.cluster.domain.enums.CloudProvider;
import com.coelhotechne.detection_system_home_api.cluster.domain.enums.ClusterRuntime;
import com.coelhotechne.detection_system_home_api.cluster.domain.enums.NodeStatus;
import com.coelhotechne.detection_system_home_api.globalClass.host.CpuArchitecture;
import com.coelhotechne.detection_system_home_api.globalClass.host.OsFamily;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.time.Instant;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record ClusterNodeResponse(
        String nodeId,
        boolean self,
        NodeStatus status,
        String host,
        Instant startedAt,
        Instant lastHeartbeat,
        CloudProvider cloudProvider,
        ClusterRuntime runtime,
        String region,
        String zone,
        String instanceId,
        String namespace,
        OsFamily osFamily,
        String osName,
        String osVersion,
        CpuArchitecture architecture,
        Integer cpuCores,
        Long maxMemoryMb,
        String javaVersion,
        String appVersion
) {
    public static ClusterNodeResponse of(ServerClusterNode n, String selfId){
        return new ClusterNodeResponse(
                n.getNodeId(),
                n.getNodeId().equals(selfId),
                n.getStatus(),
                n.getHost(),
                n.getStartedAt(),
                n.getLastHeartbeat(),
                n.getCloudProvider(),
                n.getRuntime(),
                n.getRegion(),
                n.getZone(),
                n.getInstanceId(),
                n.getNamespace(),
                n.getOsFamily(),
                n.getOsName(),
                n.getOsVersion(),
                n.getArchitecture(),
                n.getCpuCores(),
                n.getMaxMemoryMb(),
                n.getJavaVersion(),
                n.getAppVersion()
        );
    }
}
