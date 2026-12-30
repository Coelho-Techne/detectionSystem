package com.coelhotechne.detection_system_home_api.sensor.security;

import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Log4j2
@Component
public class SensorReplayGuard {

    static final int MAX_ENTRIES = 200_000;

    private final Clock clock;
    private final long maxAgeSeconds;
    private final Map<String, Long>seen = new ConcurrentHashMap<>();
    private final SensorReplayStore replayStore;

    public SensorReplayGuard(Clock clock,Duration maxAge){
        this(clock, maxAge,(SensorReplayStore) null);
    }

    public SensorReplayGuard(Clock clock,Duration maxAge,SensorReplayStore replayStore){
    this.clock = clock;
    this.maxAgeSeconds = Math.max(1,maxAge.toSeconds());
    this.replayStore = replayStore;
    }

    @Autowired
    public SensorReplayGuard(Clock clock,
                             @Value("${sensor.mqtt.signature-max-age:2m}") Duration maxAge,
                             ObjectProvider<SensorReplayStore>sharedStore){
    this(clock,maxAge,sharedStore.getIfAvailable());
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
        String key = key(sensorKey,signatureHex);
        Long previous = seen.putIfAbsent(key,epochSeconds);
        if (previous != null){
            return Verdict.REPLAYED;
        }

        boolean claimed;
        try {
            claimed = replayStore == null || replayStore.claim(key,epochSeconds);
        }catch (RuntimeException ex){
            seen.remove(key);
            throw ex;
        }
        if (!claimed){
            seen.remove(key);
            return Verdict.REPLAYED;
        }
        return Verdict.ACCEPTED;
    }

    public void confirm(String sensorKey,String signatureHex){
        if (replayStore != null){
            replayStore.confirm(key(sensorKey,signatureHex));
        }
    }

    public void release(String sensorKey, String signatureHex){
        String key = key(sensorKey,signatureHex);
        seen.remove(key);
        if (replayStore!=null){
            replayStore.release(key);
        }
    }

    private static String key(String sensorKey,String signatureHex){
        return sensorKey+"|"+signatureHex.toLowerCase();
    }


    @Scheduled(fixedDelay = 60_000)
    public void purgeExpired(){
        long now = clock.instant().getEpochSecond();
        purge(now);
        if (replayStore != null){
            try {
                replayStore.purgeOlderThan(now - 2 *maxAgeSeconds);
            }catch (RuntimeException ex){
                log.warn("Replay store purge failed; it will be retried in 1 min ({})",ex.getMessage());
            }
        }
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
