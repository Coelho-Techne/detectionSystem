package com.coelhotechne.detection_system_home_api.alert.infrastructure;

import com.coelhotechne.detection_system_home_api.alert.domain.AlertEscalation;
import com.coelhotechne.detection_system_home_api.alert.domain.enums.AlertStatus;
import com.coelhotechne.detection_system_home_api.alert.domain.enums.Severity;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface AlertEscalationRepository extends JpaRepository<AlertEscalation, UUID> {

    @Query("""
            select a.uuid from Alert a left join AlertEscalation e on e.alertId = a.uuid
            where a.status = :status and a.severity in :severities
              and a.firstOccurredAt > :oldest
              and ((e.alertId is null and a.firstOccurredAt <= :firstDue)
                or (e.level < :maxLevel and e.lastEscalatedAt <= :repeatDue))
            order by a.firstOccurredAt
            """)
    List<UUID>findDue(@Param("status")AlertStatus status,
                      @Param("severities")Collection<Severity>severities,
                      @Param("oldest")Instant oldest,
                      @Param("firstDue")Instant firstDue,
                      @Param("repeatDue")Instant repeatDue,
                      @Param("maxLevel")int maxLevel,
                      Limit limit);

    @Modifying
    @Query("delete from AlertEscalation e where e.lastEscalatedAt < :threshold")
    int deleteOlderThan(@Param("threshold")Instant threshold);
}
