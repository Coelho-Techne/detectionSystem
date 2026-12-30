package com.coelhotechne.detection_system_home_api.zone.application;

import com.coelhotechne.detection_system_home_api.cam.infrastructure.CamRepository;
import com.coelhotechne.detection_system_home_api.device.infrastructure.DeviceAlertSubscriptionRepository;
import com.coelhotechne.detection_system_home_api.location.infrastructure.LocationRepository;
import com.coelhotechne.detection_system_home_api.sensor.infrastructure.SensorRepository;
import com.coelhotechne.detection_system_home_api.watchActuator.infrastructure.SmartWatchActuatorRepository;
import com.coelhotechne.detection_system_home_api.zone.api.dto.ZoneMapper;
import com.coelhotechne.detection_system_home_api.zone.api.dto.ZoneRequest;
import com.coelhotechne.detection_system_home_api.zone.api.dto.ZoneResponse;
import com.coelhotechne.detection_system_home_api.zone.domain.Zone;
import com.coelhotechne.detection_system_home_api.zone.exceptions.ZoneInUseException;
import com.coelhotechne.detection_system_home_api.zone.exceptions.ZoneNotFoundException;
import com.coelhotechne.detection_system_home_api.zone.infrastructure.ZoneRepository;
import lombok.AllArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
@Log4j2
@AllArgsConstructor
public class ZoneServiceImp implements ZoneService{

    private final Clock clock;
    private final ZoneMapper mapper;
    private final ZoneRepository repository;
    private final CamRepository camRepository;
    private final SensorRepository sensorRepository;
    private final LocationRepository locationRepository;
    private final DeviceAlertSubscriptionRepository subscriptionRepository;
    private final SmartWatchActuatorRepository smartWatchActuatorRepository;

    @Override
    public Zone requireZone(UUID zoneId) {
        if (zoneId==null){
            throw new NullPointerException("Zone cannot be null");
        }
        return repository.findById(zoneId)
                .orElseThrow(() -> new ZoneNotFoundException(zoneId.toString(),"Zone not found."));
    }


    @Override
    @Transactional(readOnly = true)
    public List<ZoneResponse> findZoneList() {
        return repository.findAll().stream().map(mapper::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ZoneResponse findZoneId(UUID uuid) {
        return mapper.toResponse(requireZone(uuid));
    }

    @Override
    @Transactional
    public ZoneResponse createZone(ZoneRequest zoneRequest) {
        Zone entity = new Zone();
        mapper.toEntity(entity,zoneRequest);
        entity.setCreatedZoneAtDay(LocalDate.now(clock));
        return mapper.toResponse(repository.save(entity));
    }

    @Override
    @Transactional
    public ZoneResponse updateZone(UUID uuid, ZoneRequest zoneRequest) {
        Zone updated =  requireZone(uuid);
        mapper.toEntity(updated,zoneRequest);
        return mapper.toResponse(repository.saveAndFlush(updated));
    }

    @Override
    @Transactional
    public void deleteZone(UUID uuid) {
        Zone zone = requireZone(uuid);
        long inUse =countByZoneUuid(uuid);
        if (inUse > 0) {
            throw new ZoneInUseException(uuid.toString(), inUse);
        }
        repository.delete(zone);
    }

    private long countByZoneUuid(UUID uuid){
        return sensorRepository.countByZoneUuid(uuid)
                + camRepository.countByZoneUuid(uuid)
                +locationRepository.countByZoneUuid(uuid)
                + subscriptionRepository.countByZoneUuid(uuid)
                +subscriptionRepository.countByZoneUuid(uuid)
                +smartWatchActuatorRepository.countByZoneUuid(uuid);
    }
}
