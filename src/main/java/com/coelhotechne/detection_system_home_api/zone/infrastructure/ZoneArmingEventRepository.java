package com.coelhotechne.detection_system_home_api.zone.infrastructure;

import com.coelhotechne.detection_system_home_api.zone.domain.ZoneArmingEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface ZoneArmingEventRepository extends JpaRepository<ZoneArmingEvent,Long> {

    Optional<ZoneArmingEvent>findFirstByZoneUuidAndChangedAtLessThanEqualOrderByChangedAtDescIdDesc(UUID zoneId, Instant at);

    Page<ZoneArmingEvent>findByZoneUuidOrderByChangedAtDescIdDesc(UUID zoneId, Pageable pageable);
}
