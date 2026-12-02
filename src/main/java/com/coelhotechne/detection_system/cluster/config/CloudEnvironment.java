package com.coelhotechne.detection_system.cluster.config;

import com.coelhotechne.detection_system.cluster.domain.enums.CloudProvider;
import com.coelhotechne.detection_system.cluster.domain.enums.ClusterRuntime;

public record CloudEnvironment(
        CloudProvider provider,
        ClusterRuntime runtime,
        String region,
        String zone,
        String instanceId,
        String namespace
) {
    public static final CloudEnvironment UNKNOWN =
            new CloudEnvironment(CloudProvider.UNKNOWN, ClusterRuntime.HOST, null, null, null, null);
}
