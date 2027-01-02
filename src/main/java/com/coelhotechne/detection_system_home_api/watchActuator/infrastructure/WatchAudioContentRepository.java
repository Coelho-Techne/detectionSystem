package com.coelhotechne.detection_system_home_api.watchActuator.infrastructure;

import com.coelhotechne.detection_system_home_api.watchActuator.domain.WatchAudioContent;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface WatchAudioContentRepository extends JpaRepository<WatchAudioContent, UUID> {
    @Modifying
    @Query("delete from WatchAudioContent c where c.clipId = :clipId")
    int deleteContent(@Param("clipId") UUID clipId);
}

