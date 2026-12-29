package com.coelhotechne.detection_system.sensor.security;

public interface SensorReplayStore {
    boolean claim(String replayKey, long epochSeconds);
    void  confirm(String replayKey);
    void  release(String replayKey);
    int purgeOlderThan(long olderThanEpochSeconds);
}
