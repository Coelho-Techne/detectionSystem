package com.coelhotechne.detection_system.watchActuator.infrastructure;

import com.coelhotechne.detection_system.watchActuator.domain.WatchLiveState;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface WatchLiveStateRepository extends JpaRepository<WatchLiveState, UUID> {
}
