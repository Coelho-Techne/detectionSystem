package com.coelhotechne.detection_system_home_api.watchActuator.infrastructure;

import com.coelhotechne.detection_system_home_api.watchActuator.domain.WatchEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface WatchEventRepository extends JpaRepository<WatchEvent, UUID> {
    @Query("select e.eventId from WatchEvent e where e.watchId = :watchId and e.eventId in :ids")
    List<UUID>findExistingEventIds(@Param("watchId")UUID watchId, @Param("ids")Collection<UUID>ids);

    Page<WatchEvent> findByWatchId(UUID watchId, Pageable pageable);

    @Modifying
    @Query("delete from WatchEvent e where e.watchId = :watchId")
    int deleteByWatch(@Param("watchId")UUID watchId);

    @Modifying
    @Query("delete from WatchEvent e where e.occurredAt < :threshold")
    int deleteOlderThan(@Param("threshold")Instant threshold);
}
