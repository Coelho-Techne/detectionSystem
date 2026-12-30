package com.coelhotechne.detection_system_home_api.cluster.bus;

import com.coelhotechne.detection_system_home_api.alert.notification.AlertNotification;

import java.util.List;
import java.util.UUID;

public record ClusterMessage(
        Type type,
        String origin,
        AlertNotification alert,
        List<UUID>deviceIds,
        List<String>principals,
        String destination,
        Object payload
) {
    public enum Type{
        ALERT_BROADCAST,
        ALERT_DELIVER,
        SESSIONS_REVOKED,
        MESSAGE_FIELD,
        MESSAGE_LOST,
        STOMP_RELAY
    }
    public ClusterMessage(Type type, String origin,AlertNotification alert,List<UUID>deviceIds,List<String>principals){
        this(type,origin,alert,deviceIds,principals,null,null);
    }
    public ClusterMessage{
        deviceIds = deviceIds == null ? List.of(): List.copyOf(deviceIds);
        principals = principals == null ? List.of(): List.copyOf(principals);
    }
}
