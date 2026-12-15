package com.coelhotechne.detection_system.watchActuator.application;


import com.coelhotechne.detection_system.watchActuator.api.dto.link.WatchHeartbeatRequest;
import com.coelhotechne.detection_system.watchActuator.api.dto.link.WatchHeartbeatResponse;

import java.util.UUID;

public interface WatchLinkService {
    WatchHeartbeatResponse heartbeat(UUID watchId, WatchHeartbeatRequest r);
}
