package com.coelhotechne.detection_system_home_api.watchActuator.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

import java.time.Duration;


@ConfigurationProperties(prefix = "watch.link")
public record WatchLinkProperties(
        Duration maxClockSkew,
        Duration maxBackfill,
        Duration eventRetention,
        Integer heartRateMin,
        Integer heartRateMax,
        Integer spo2Min,
        Double geofenceMargin,
        DataSize audioMaxSize,
        Duration audioMaxDuration,
        Duration audioRetention,
        String audioStorageDir,
        Integer inboxLimit
) {
    public WatchLinkProperties{
        maxClockSkew = maxClockSkew != null ? maxClockSkew : Duration.ofMinutes(5);
        maxBackfill = maxBackfill != null ? maxBackfill : Duration.ofDays(2);
        eventRetention = eventRetention != null ? eventRetention : Duration.ofDays(365);
        heartRateMin = heartRateMin != null ? heartRateMin : 40;
        heartRateMax = heartRateMax != null ? heartRateMax : 150;
        spo2Min = spo2Min != null ? spo2Min : 90;
        geofenceMargin = geofenceMargin != null ? geofenceMargin : 25.0;
        audioMaxSize = audioMaxSize != null ? audioMaxSize : DataSize.ofMegabytes(1);
        audioMaxDuration = audioMaxDuration != null ? audioMaxDuration : Duration.ofSeconds(60);
        audioRetention = audioRetention != null ? audioRetention : Duration.ofDays(30);
        audioStorageDir = audioStorageDir != null && !audioStorageDir.isBlank() ? audioStorageDir : "./data/watch-audio";
        inboxLimit = inboxLimit != null ? inboxLimit : 50;
        if (heartRateMin>=heartRateMax){
            throw new IllegalArgumentException("watch.link.heart-rate-min must be < watch.link.heart-rate-max");
        }
        if (eventRetention.compareTo(maxBackfill)<0){
            throw new IllegalArgumentException("watch.link.event-retention must be >= watch.link.max-backfill");
        }
        if (audioMaxSize.toBytes()<1024 || audioMaxSize.toBytes()>DataSize.ofMegabytes(20).toBytes()){
            throw new IllegalArgumentException("watch.link.audio-max-size must be between 1KB and 20MB");
        }
    }

    public long audioMaxBytes(){
        return audioMaxSize.toBytes();
    }
}
