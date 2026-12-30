package com.coelhotechne.detection_system_home_api.cam.infrastructure;

import com.coelhotechne.detection_system_home_api.cam.domain.base.BaseCam;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface CamRepository extends JpaRepository<BaseCam, UUID> {
    long countByZoneUuid(UUID zoneId);
}
