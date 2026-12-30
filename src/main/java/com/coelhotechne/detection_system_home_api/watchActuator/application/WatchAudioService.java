package com.coelhotechne.detection_system_home_api.watchActuator.application;

import com.coelhotechne.detection_system_home_api.watchActuator.api.dto.link.WatchAudioResponse;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.SmartWatchActuator;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.UUID;

public interface WatchAudioService {
    SmartWatchActuator requireWatch(UUID watchId);
    WatchAudioResponse sendToWatch(UUID watchId, WatchAudioServiceImpl.Upload upload, String operator);
    WatchAudioResponse receiveFromWatch(UUID watchId, WatchAudioServiceImpl.Upload upload);
    List<WatchAudioResponse>pendingForWatch(UUID watchId);
    Page<WatchAudioResponse> list(UUID watchId, Pageable pageable);
    WatchAudioServiceImpl.Content content(UUID watchId,UUID clipId);
    WatchAudioResponse markPlayed(UUID watchId, UUID clipId);
    int deleteAllOf(UUID watchId);
    int purgeExpired(int batchSize);
}
