package com.coelhotechne.detection_system_home_api.serverCoupling.infrastructure;

import com.coelhotechne.detection_system_home_api.serverCoupling.domain.SystemNode;
import com.coelhotechne.detection_system_home_api.serverCoupling.domain.enums.NodeConnectionState;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface SystemNodeRepository extends JpaRepository<SystemNode, UUID> {
    boolean existsByNodeIdentifier(String nodeIdentifier);

    @Query("""
            select n.uuid from SystemNode n
             where n.connectionState = :online and n.lastSeenAt < :threshold
            """)
    List<UUID>findStaleOnline(@Param("threshold")Instant threshold,
                              @Param("online") NodeConnectionState online);
}
