package com.coelhotechne.detection_system_home_api.autonomousDevice.infrastructure;

import com.coelhotechne.detection_system_home_api.autonomousDevice.domain.AgentActionRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface AgentActionRecordRepository extends JpaRepository<AgentActionRecord, UUID> {
    Page<AgentActionRecord> findByAgentId(UUID agentId, Pageable pageable);
}
