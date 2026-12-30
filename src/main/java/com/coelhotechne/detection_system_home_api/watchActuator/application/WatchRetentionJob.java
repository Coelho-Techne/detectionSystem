package com.coelhotechne.detection_system_home_api.watchActuator.application;


import com.coelhotechne.detection_system_home_api.cluster.application.ClusterLockService;
import com.coelhotechne.detection_system_home_api.watchActuator.config.WatchLinkProperties;
import com.coelhotechne.detection_system_home_api.watchActuator.infrastructure.WatchEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;

@Log4j2
@Component
@RequiredArgsConstructor
public class WatchRetentionJob {

    private static final int AUDIO_BATCH = 500;

    private final Clock clock;
    private final TransactionTemplate template;
    private final WatchAudioServiceImpl audioService;
    private final ClusterLockService lockService;
    private final WatchLinkProperties properties;
    private final WatchEventRepository eventRepository;

    @Scheduled(cron = "${watch.link.retention-cron:0 45 3 * * *}")
    public void purge(){
        lockService.runExclusively("watch-retention", Duration.ofHours(1),Duration.ofMinutes(10),this::purgeNow);
    }

    void purgeNow(){
        Integer events = template.execute(s-> eventRepository.deleteOlderThan(clock.instant().minus(properties.eventRetention())));
        int audio = 0;
        int batch;
        do {
            batch = audioService.purgeExpired(AUDIO_BATCH);
            audio+=batch;
        }while (batch == AUDIO_BATCH);
        if ((events!=null && events > 0) || audio> 0){
            log.info("Watch retention: {} event(s) and {} audio clip(s) removed",events,audio);
        }
    }
}
