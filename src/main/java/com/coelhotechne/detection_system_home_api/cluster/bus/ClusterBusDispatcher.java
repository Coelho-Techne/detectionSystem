package com.coelhotechne.detection_system_home_api.cluster.bus;


import com.coelhotechne.detection_system_home_api.alert.config.StompSessionRegistry;
import com.coelhotechne.detection_system_home_api.alert.notification.StompAlertChannel;
import com.coelhotechne.detection_system_home_api.cluster.config.ClusterProperties;
import lombok.AllArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

@Log4j2
@Component
public class ClusterBusDispatcher implements ClusterBusListener{

    static final List<String>RELAY_PREFIXES = List.of("/topic/devices/", "/topic/watches/");

    private final ObjectMapper mapper;
    private final ClusterProperties properties;
    private final StompAlertChannel alertChannel;
    private final StompSessionRegistry sessionRegistry;
    private final ObjectProvider<SimpMessagingTemplate>messaging;

    @Autowired
    public ClusterBusDispatcher(ObjectMapper mapper, ClusterProperties properties,StompAlertChannel alertChannel,
                                StompSessionRegistry sessionRegistry,ObjectProvider<SimpMessagingTemplate> messaging){
        this.mapper = mapper;
        this.properties = properties;
        this.alertChannel = alertChannel;
        this.sessionRegistry = sessionRegistry;
        this.messaging = messaging;
    }

    public ClusterBusDispatcher(ObjectMapper mapper, ClusterProperties properties, StompAlertChannel alertChannel,
                                StompSessionRegistry sessionRegistry){
        this(mapper,properties,alertChannel,sessionRegistry,null);
    }

    @Override
    public void onMessage(byte[] payload) {
        ClusterMessage message;
        try {
            message = mapper.readValue(payload,ClusterMessage.class);
        }catch (JacksonException ex){
            log.warn("Cluster bus: unreadable message discarded ({})",ex.getOriginalMessage());
            return;
        }
        if (message==null || message.type() == null || properties.nodeId().equals(message.origin())){
            return;
        }
        switch (message.type()){
            case ALERT_BROADCAST -> {
                if (message.alert()!=null){
                    alertChannel.broadcast(message.alert());
                }
            }
            case ALERT_DELIVER -> {
                if (message.alert() !=null && !message.deviceIds().isEmpty()){
                    alertChannel.deliverToDevices(message.alert(),message.deviceIds());
                }
            }
            case SESSIONS_REVOKED -> sessionRegistry.closeSessionsOf(message.principals());
            case STOMP_RELAY -> relay(message);
            default -> log.debug("Cluster bus: message type {} ignored",message.type());
        }
    }

    private void relay(ClusterMessage clusterMessage){
        String destination = clusterMessage.destination();
        if (destination == null || clusterMessage.payload() == null || destination.contains("..") || RELAY_PREFIXES.stream().noneMatch(destination::startsWith)){
            log.warn("Cluster bus : STOMP relay to '{}' refused",destination);
            return;
        }
        if (messaging != null){
            messaging.ifAvailable(m -> m.convertAndSend(destination,clusterMessage.payload()));
        }
    }
}
