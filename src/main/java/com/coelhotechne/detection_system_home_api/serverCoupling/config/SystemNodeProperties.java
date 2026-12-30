package com.coelhotechne.detection_system_home_api.serverCoupling.config;


import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "system-node")
public record SystemNodeProperties(
        Duration heartbeatInterval,
        Duration offlineAfter,
        Duration maxClockSkew

) {

    public SystemNodeProperties{
        heartbeatInterval = heartbeatInterval != null ? heartbeatInterval : Duration.ofSeconds(30);
        offlineAfter = offlineAfter != null ? offlineAfter: Duration.ofSeconds(90);
        maxClockSkew = maxClockSkew != null ? maxClockSkew : Duration.ofMinutes(2);
        if (heartbeatInterval.isNegative() || heartbeatInterval.isZero()){
            throw new IllegalArgumentException("system-node.heartbeat-interval must be positive");
        }
        if (offlineAfter.compareTo(heartbeatInterval.multipliedBy(2))<0){
            throw new IllegalArgumentException("system-node.offline-after must be at least 2x system-node.heartbeat-interval");
        }
    }
}
