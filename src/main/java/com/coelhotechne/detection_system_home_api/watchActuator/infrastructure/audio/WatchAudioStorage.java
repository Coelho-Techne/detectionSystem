package com.coelhotechne.detection_system_home_api.watchActuator.infrastructure.audio;

import java.util.Optional;
import java.util.UUID;

public interface WatchAudioStorage {
    void store(UUID clipId,byte[] content);
    Optional<byte[]>read(UUID clipId);
    void delete(UUID clipId);
}
