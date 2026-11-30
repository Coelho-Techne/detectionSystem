package com.coelhotechne.detection_system.serverCoupling.application;

import java.util.Optional;
import java.util.UUID;

public interface SystemNodeDirectory {
    Optional<String>identifierOf(UUID nodeId);
}
