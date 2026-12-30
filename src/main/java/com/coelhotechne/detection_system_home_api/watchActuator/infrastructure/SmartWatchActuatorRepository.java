package com.coelhotechne.detection_system_home_api.watchActuator.infrastructure;

import com.coelhotechne.detection_system_home_api.watchActuator.domain.SmartWatchActuator;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.UUID;

public interface SmartWatchActuatorRepository extends JpaRepository<SmartWatchActuator, UUID> {

    boolean existsBySerialNumber(String serialNumber);

    long countByZoneUuid(UUID zoneId);

    @Modifying(flushAutomatically = true)
    @Query("update Device d set d.lastCommunication = :at where d.uuid = :id")
    int touchLastCommunication(@Param("id") UUID watchId, @Param("at") LocalDateTime at);

}
