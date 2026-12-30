package com.coelhotechne.detection_system_home_api.watchActuator.infrastructure.audio;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public class InMemoryWatchAudioStorage implements WatchAudioStorage{

    private final Map<UUID, byte[]> clips = new ConcurrentHashMap<>();

    @Override
    public void store(UUID clipId, byte[] content) {
        clips.put(clipId,content.clone());
    }

    @Override
    public Optional<byte[]> read(UUID clipId) {
        return Optional.ofNullable(clips.get(clipId)).map(byte[]::clone);
    }

    @Override
    public void delete(UUID clipId) {
        clips.remove(clipId);
    }
}
