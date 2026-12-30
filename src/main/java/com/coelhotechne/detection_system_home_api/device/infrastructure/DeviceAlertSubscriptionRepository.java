package com.coelhotechne.detection_system_home_api.device.infrastructure;

import com.coelhotechne.detection_system_home_api.alert.domain.enums.Severity;
import com.coelhotechne.detection_system_home_api.device.domain.Device;
import com.coelhotechne.detection_system_home_api.device.domain.DeviceAlertSubscription;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DeviceAlertSubscriptionRepository extends JpaRepository<DeviceAlertSubscription, UUID> {

    @EntityGraph(attributePaths = "zone")
    List<DeviceAlertSubscription> findByDeviceUuid(UUID deviceId);

    Optional<DeviceAlertSubscription>findByDeviceUuidAndZoneUuid(UUID deviceId,UUID zoneId);

    Optional<DeviceAlertSubscription>findByDeviceUuidAndZoneIsNull(UUID deviceId);

    Optional<DeviceAlertSubscription>findByUuidAndDeviceUuid(UUID subscriptionId,UUID deviceIa);

    @Modifying
    void deleteByDeviceUuid(UUID deviceId);

    long countByZoneUuid(UUID zoneId);

    @Query("""
            select distinct s.device from DeviceAlertSubscription s
            where s.active = true
              and s.device.status = true
              and (s.zone is null or s.zone.uuid = :zoneId)
              and s.minSeverity in :acceptedMinSeverities
            """)
    List<Device>findRecipients(@Param("zoneId")
                               UUID zoneId,
                               @Param("acceptedMinSeverities")
                               Collection<Severity> acceptedMinSeverities);
}
