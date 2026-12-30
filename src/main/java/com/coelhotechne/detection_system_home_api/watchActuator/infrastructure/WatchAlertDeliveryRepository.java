package com.coelhotechne.detection_system_home_api.watchActuator.infrastructure;

import com.coelhotechne.detection_system_home_api.watchActuator.domain.WatchAlertDelivery;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchAlertDeliveryStatus;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WatchAlertDeliveryRepository extends JpaRepository<WatchAlertDelivery, UUID> {
    Optional<WatchAlertDelivery>findByWatchIdAndAlertId(UUID watchId, UUID alertId);

    List<WatchAlertDelivery>findByWatchIdInAndAlertId(Collection<UUID> watchIds,UUID alertId);
    List<WatchAlertDelivery>findByAlertId(UUID alertId);
    List<WatchAlertDelivery>findByWatchIdAndStatusInOrderByQueuedAtDesc(UUID watchId, Collection<WatchAlertDeliveryStatus>statuses,
                                                                    Pageable pageable);

    long countByWatchIdAndStatusIn(UUID watchId,Collection<WatchAlertDeliveryStatus>statuses);

    @Modifying
    @Query("delete from WatchAlertDelivery d where d.watchId = :watchId")
    int deleteByWatch(@Param("watchId") UUID watchId);
}
