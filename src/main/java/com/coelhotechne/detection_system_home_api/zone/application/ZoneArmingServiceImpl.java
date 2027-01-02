package com.coelhotechne.detection_system_home_api.zone.application;

import com.coelhotechne.detection_system_home_api.zone.api.dto.ZoneArmingResponse;
import com.coelhotechne.detection_system_home_api.zone.domain.ZoneArmingEvent;
import com.coelhotechne.detection_system_home_api.zone.infrastructure.ZoneArmingEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Log4j2
@Service
@RequiredArgsConstructor
public class ZoneArmingServiceImpl implements ZoneArmingService{

    private final Clock clock;
    private final ZoneService zoneService;
    private final ZoneArmingEventRepository repository;

    @Override
    @Transactional(readOnly = true)
    public boolean isArmed(UUID zoneId, Instant at) {
        ZoneArmingEvent last = lastUntil(zoneId,at);
        return last == null || last.isArmedAt(at);
    }

    @Override
    @Transactional(readOnly = true)
    public ZoneArmingResponse current(UUID zoneId) {
        zoneService.requireZone(zoneId);
        Instant now = clock.instant();
        return ZoneArmingResponse.of(zoneId,lastUntil(zoneId,now),now);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ZoneArmingResponse> history(UUID zoneId, Pageable pageable) {
        zoneService.requireZone(zoneId);
        return repository.findByZoneUuidOrderByChangedAtDescIdDesc(zoneId,pageable)
                .map(e -> ZoneArmingResponse.of(zoneId,e,e.getChangedAt()));
    }

    @Override
    @Transactional
    public ZoneArmingResponse arm(UUID zoneId, String user) {
        Instant now = clock.instant();
        ZoneArmingEvent saved = repository.save(ZoneArmingEvent.arm(zoneService.requireZone(zoneId),user,now));
        log.info("Zone {} armed by {}",zoneId,user);
        return ZoneArmingResponse.of(zoneId,saved,now);
    }

    @Override
    @Transactional
    public ZoneArmingResponse disarm(UUID zoneId, Instant until, String user) {
        Instant now = clock.instant();
        ZoneArmingEvent saved = repository.save(ZoneArmingEvent.disarm(zoneService.requireZone(zoneId),until,user,now));
        log.info("Zone {} disarmed by {} until {} ",zoneId,user,until == null ? "someone arms it" : until);
        return ZoneArmingResponse.of(zoneId,saved,now);
    }

    private ZoneArmingEvent lastUntil(UUID zoneId, Instant at){
        return repository.findFirstByZoneUuidAndChangedAtLessThanEqualOrderByChangedAtDescIdDesc(zoneId,at).orElse(null);
    }
}
