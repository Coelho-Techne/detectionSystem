package com.coelhotechne.detection_system_home_api.cluster.infrastructure;

import com.coelhotechne.detection_system_home_api.cluster.domain.ServerClusterNode;
import com.coelhotechne.detection_system_home_api.cluster.domain.enums.NodeStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface ServerNodeRepository extends JpaRepository<ServerClusterNode, String> {
    List<ServerClusterNode>findByStatusOrderByNodeId(NodeStatus status);

    List<ServerClusterNode>findAllByOrderByNodeId();

    /** Apaga nós que saíram (LEFT) ou caíram (DOWN) há mais tempo que cluster.node-retention. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            delete from ServerClusterNode n
            where n.status in :gone and n.lastHeartbeat < :threshold
            """)
    int deleteGone(@Param("threshold") Instant threshold,
                   @Param("gone") Collection<NodeStatus> gone);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update ServerClusterNode n set n.status = :down
            where n.status = :up and n.lastHeartbeat < :threshold
            """)
    int markStale(@Param("threshold") Instant threshold,
                  @Param("up") NodeStatus up,
                  @Param("down") NodeStatus down);
}
