package com.coelhotechne.detection_system_home_api.cluster.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

import java.net.InetAddress;
import java.time.Duration;
import java.util.UUID;

@ConfigurationProperties(prefix = "cluster")
public record ClusterProperties(
        Boolean enabled,
        String nodeId,
        Duration heartbeatInterval,
        Duration nodeTimeout,
        String busTopic,
        String mqttShareGroup,
        Cloud cloud,
        Duration nodeRetention
) {
    public ClusterProperties(Boolean enabled,
                             String nodeId,
                             Duration heartbeatInterval,
                             Duration nodeTimeout,
                             String busTopic,
                             String mqttShareGroup){
        this(enabled,
                nodeId,
                heartbeatInterval,
                nodeTimeout,
                busTopic,
                mqttShareGroup,
                null,
                null);
    }

    @ConstructorBinding
    public ClusterProperties{
        enabled = enabled != null ? enabled : Boolean.FALSE;
        nodeId = nodeId != null && !nodeId.isBlank() ? nodeId.trim() : defaultNodeId();
        heartbeatInterval = heartbeatInterval !=null ? heartbeatInterval:Duration.ofSeconds(10);
        nodeTimeout = nodeTimeout != null ? nodeTimeout : Duration.ofSeconds(30);
        busTopic = busTopic != null && !busTopic.isBlank() ? busTopic.trim() :"detection-system/cluster/events";
        mqttShareGroup = mqttShareGroup != null && !mqttShareGroup.isBlank() ? mqttShareGroup.trim() : "detection-system";
        cloud = cloud != null ? cloud : new Cloud(null, null, null, null, null);
        nodeRetention = nodeRetention != null ? nodeRetention : Duration.ofDays(7);
        if (nodeRetention.compareTo(nodeTimeout)<=0){
            throw new IllegalArgumentException("cluster.node-retention must be longer than cluster.node-timeout");
        }
        if (!nodeId.matches("[A-Za-z0-9._-]{1,64}")){
            throw new IllegalArgumentException("cluster.node-id must match [A-Za-z0-9._-]{1,64}: "+nodeId);
        }
        if (nodeTimeout.compareTo(heartbeatInterval.multipliedBy(2))<0){
            throw new IllegalArgumentException("cluster.node-timeout must be at least 2x cluster.heartbeat-interval");
        }
        if (busTopic.contains("+")||busTopic.contains("#")){
            throw new IllegalArgumentException("cluster.bus-topic must not contain MQTT wildcards");
        }if (!mqttShareGroup.matches("[A-Za-z0-9._-]{1,64}")){
            throw new IllegalArgumentException("cluster.mqtt-share-group must match [A-Za-z0-9._-]{1,64}");
        }
        if (heartbeatInterval.isZero() || heartbeatInterval.isNegative()) {
            throw new IllegalArgumentException("cluster.heartbeat-interval must be positive");
        }

        if (nodeTimeout.isZero() || nodeTimeout.isNegative()) {
            throw new IllegalArgumentException("cluster.node-timeout must be positive");
        }

        if (nodeRetention.isZero() || nodeRetention.isNegative()) {
            throw new IllegalArgumentException("cluster.node-retention must be positive");
        }
    }
    public boolean isEnabled(){return Boolean.TRUE.equals(enabled);}

    public record Cloud(String provider, String region, String zone, String instanceId, Boolean autoDetect) {
        public boolean isAutoDetect() {
            return autoDetect == null || autoDetect;
        }
    }
    private static String defaultNodeId(){
        String host;
        try {
            host = InetAddress.getLocalHost().getHostName();
        }catch (Exception ex){
            host = "node";
        }
        String safe = host.replaceAll("[^A-Za-z0-9._-]", "-");
        if (safe.length()>50){
            safe = safe.substring(0,50);
        }
        return safe+"-"+ UUID.randomUUID().toString()
                .substring(0,8);
    }
}
