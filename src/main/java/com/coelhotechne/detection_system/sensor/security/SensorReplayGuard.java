package com.coelhotechne.detection_system.sensor.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class SensorReplayGuard {

    static final int MAX_ENTRIES = 200_000;

    private final Clock clock;
    private final long maxAgeSeconds;
    private final Map<String, Long>seen = new ConcurrentHashMap<>();

    public SensorReplayGuard(Clock clock,
                             @Value("${sensor.mqtt.signature-max-age:2m}") Duration maxAge){
        this.clock = clock;
        this.maxAgeSeconds = Math.max(1,maxAge.toSeconds());
    }

    public enum Verdict{
        ACCEPTED,
        STALE,
        REPLAYED,
        OVERLOAD
    }

    public Verdict check(String sensorKey,long epochSeconds, String signatureHex){
        long now = clock.instant().getEpochSecond();
        if (Math.abs(now - epochSeconds)>maxAgeSeconds){
            return Verdict.STALE;
        }
        if (seen.size()>=MAX_ENTRIES){
            purge(now);
            if (seen.size()>=MAX_ENTRIES){
                return Verdict.OVERLOAD;
            }
        }
        Long previous = seen.putIfAbsent(sensorKey+"|"+signatureHex.toLowerCase(),epochSeconds);
        return previous == null ? Verdict.ACCEPTED : Verdict.REPLAYED;
    }

    @Scheduled(fixedDelay = 60_000)
    public void purgeExpired(){
        purge(clock.instant().getEpochSecond());
    }

    void purge(long nowEpochSeconds){
        Iterator<Map.Entry<String, Long>>it = seen.entrySet().iterator();
        while (it.hasNext()){
            if (Math.abs(nowEpochSeconds - it.next().getValue())>maxAgeSeconds){
                it.remove();
            }
        }
    }

    int size(){
        return seen.size();
    }
}
