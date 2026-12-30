package com.coelhotechne.detection_system_home_api.watchActuator.infrastructure;

import com.coelhotechne.detection_system_home_api.watchActuator.domain.WatchLiveState;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface WatchLiveStateRepository extends JpaRepository<WatchLiveState, UUID> {
}
