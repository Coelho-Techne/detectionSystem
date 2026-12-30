package com.coelhotechne.detection_system_home_api.watchActuator.infrastructure;

import com.coelhotechne.detection_system_home_api.watchActuator.domain.WatchAudioClip;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchAudioDirection;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface WatchAudioClipRepository extends JpaRepository<WatchAudioClip, UUID> {
    Optional<WatchAudioClip> findByUuidAndWatchId(UUID uuid, UUID watchId);
    Page<WatchAudioClip> findByWatchId(UUID watchId, Pageable pageable);

    List<WatchAudioClip>findByWatchIdAndDirectionAndPlayedAtIsNullAndExpiresAtAfterOrderByCreatedAtAsc(
            UUID watchId, WatchAudioDirection direction, Instant now);

    List<WatchAudioClip>findByWatchIdAndAlertIdAndDirection(UUID watchId,UUID alertId,WatchAudioDirection direction);


    long countByWatchIdAndDirectionAndPlayedAtIsNullAndExpiresAtAfter(UUID watchId, WatchAudioDirection direction, Instant now);


    List<WatchAudioClip>findByWatchId(UUID watchId);

    @Query("select c from WatchAudioClip c where c.expiresAt < :now order by c.expiresAt")
    List<WatchAudioClip>findExpired(@Param("now")Instant now, Pageable pageable);

}
