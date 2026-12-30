package com.coelhotechne.detection_system_home_api.watchActuator.application;

import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchAudioDirection;
import com.coelhotechne.detection_system_home_api.watchActuator.event.WatchAlertResponded;
import com.coelhotechne.detection_system_home_api.watchActuator.event.WatchAudioStored;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class WatchPushNotifier {
    static final String WATCH_AUDIO = "/topic/devices/%s/audio";
    static final String OPERATOR_AUDIO = "/topic/watches/audio";
    static final String OPERATOR_RESPONSES = "/topic/watches/responses";


    private final ObjectProvider<SimpMessagingTemplate>messagingTemplates;

    public WatchPushNotifier(ObjectProvider<SimpMessagingTemplate>messaging){
        this.messagingTemplates = messaging;
    }
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAudio(WatchAudioStored event){
        String destination = event.direction() == WatchAudioDirection.TO_WATCH ?
                WATCH_AUDIO.formatted(event.watchId())
                : OPERATOR_AUDIO;
        messagingTemplates.ifAvailable(m -> m.convertAndSend(destination,event));
    }
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onResponse(WatchAlertResponded event){
        messagingTemplates.ifAvailable(m->m.convertAndSend(OPERATOR_RESPONSES,event));
    }
}
