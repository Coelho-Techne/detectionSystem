package com.coelhotechne.detection_system_home_api.watchActuator.application;


import com.coelhotechne.detection_system_home_api.watchActuator.api.dto.link.*;

import java.util.List;
import java.util.UUID;

public interface WatchLinkService {
    WatchHeartbeatResponse heartbeat(UUID watchId, WatchHeartbeatRequest r);
    WatchIngestResponse ingestEvents(UUID watchId, WatchEventBatchRequest batchRequest);
    List<WatchInboxItem> inbox(UUID watchId, boolean pendingOnly);
    void receipt(UUID watchId, UUID alertId,WatchAlertReceiptRequest.Receipt receipt);
    WatchAlertResponseResult respond(UUID watchId, UUID alertId,WatchAlertResponseRequest request);
}
