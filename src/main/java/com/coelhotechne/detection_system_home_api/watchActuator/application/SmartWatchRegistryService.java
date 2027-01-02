package com.coelhotechne.detection_system_home_api.watchActuator.application;

import com.coelhotechne.detection_system_home_api.batterysupply.domain.PowerSupply;
import com.coelhotechne.detection_system_home_api.device.api.dto.auth.DeviceKeyGenerator;
import com.coelhotechne.detection_system_home_api.device.infrastructure.DeviceAlertSubscriptionRepository;
import com.coelhotechne.detection_system_home_api.globalClass.security.AccessKeyHasher;
import com.coelhotechne.detection_system_home_api.security.event.SessionRevocationEvent;
import com.coelhotechne.detection_system_home_api.security.infrastructure.UserRepository;
import com.coelhotechne.detection_system_home_api.watchActuator.api.dto.*;
import com.coelhotechne.detection_system_home_api.watchActuator.api.dto.link.WatchEventResponse;
import com.coelhotechne.detection_system_home_api.watchActuator.api.dto.link.WatchLiveStateResponse;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.SmartWatchActuator;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.WatchLiveState;
import com.coelhotechne.detection_system_home_api.watchActuator.exceptions.SmartWatchNotFoundException;
import com.coelhotechne.detection_system_home_api.watchActuator.exceptions.SmartWatchSerialConflictException;
import com.coelhotechne.detection_system_home_api.watchActuator.infrastructure.SmartWatchActuatorRepository;
import com.coelhotechne.detection_system_home_api.watchActuator.infrastructure.WatchAlertDeliveryRepository;
import com.coelhotechne.detection_system_home_api.watchActuator.infrastructure.WatchEventRepository;
import com.coelhotechne.detection_system_home_api.watchActuator.infrastructure.WatchLiveStateRepository;
import com.coelhotechne.detection_system_home_api.zone.application.ZoneService;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.UUID;

@Log4j2
@Service
@RequiredArgsConstructor
public class SmartWatchRegistryService {
    private final Clock clock;
    private final SmartWatchMapper mapper;
    private final ZoneService zoneService;
    private final UserRepository userRepository;
    private final WatchAudioService audioService;
    private final DeviceKeyGenerator keyGenerator;
    private final AccessKeyHasher accessKeyHasher;
    private final WatchEventRepository eventRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final WatchLiveStateRepository liveStateRepository;
    private final WatchAlertDeliveryRepository deliveryRepository;
    private final SmartWatchActuatorRepository actuatorRepository;
    private final DeviceAlertSubscriptionRepository subscriptionRepository;

    @Transactional
    public SmartWatchActuatorCreatedResponse register(SmartWatchActuatorCreateRequest request){
        Objects.requireNonNull(request,"request is required");
        String serial = SmartWatchActuator.normalizeSerial(request.serialNumber());
        if (actuatorRepository.existsBySerialNumber(serial)){
            throw new SmartWatchSerialConflictException(serial);
        }
        PowerSupply powerSupply = request.powerSupply();
        if (powerSupply == null || powerSupply.getType() == null){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"power_supply.type is required");
        }
        SmartWatchActuator watchActuator = new SmartWatchActuator();
        watchActuator.assignSerialNumber(serial);
        mapper.apply(watchActuator,request);
        applyLinks(watchActuator,request);
        watchActuator.setPowerSupply(powerSupply);
        String rawKey = keyGenerator.generate();
        watchActuator.issueAccessKey(accessKeyHasher.hash(rawKey));
        watchActuator.setLastCommunication(LocalDateTime.now(clock));
        SmartWatchActuator saved = actuatorRepository.saveAndFlush(watchActuator);
        log.info("Smart watch {} registered (serial: {})",saved.getUuid(),saved.getSerialNumber());
        return new SmartWatchActuatorCreatedResponse(mapper.toResponse(saved),rawKey);
    }

    @Transactional(readOnly = true)
    public Page<SmartWatchActuatorResponse>list(Pageable pageable){
        return actuatorRepository.findAll(pageable).map(mapper::toResponse);
    }

    @Transactional(readOnly = true)
    public SmartWatchActuatorResponse get(UUID watchId){
        return  mapper.toResponse(requireWatch(watchId));
    }

    @Transactional
    public SmartWatchActuatorResponse update(UUID watchId,SmartWatchActuatorUpdatedRequest request){
        SmartWatchActuator watch = requireWatch(watchId);
        boolean wasActive  = watch.isActive();
        mapper.apply(watch,request);
        applyLinks(watch,request);
        if (wasActive && !watch.isActive()){
            eventPublisher.publishEvent(SessionRevocationEvent.of(watchId.toString(),"smart watch disabled"));
        }
        return mapper.toResponse(actuatorRepository.saveAndFlush(watch));
    }
    @Transactional
    public void delete(UUID watchId){
        SmartWatchActuator watchActuator = requireWatch(watchId);
        subscriptionRepository.deleteByDeviceUuid(watchId);
        int deliveries = deliveryRepository.deleteByWatch(watchId);
        int events = eventRepository.deleteByWatch(watchId);
        int clips = audioService.deleteAllOf(watchId);
        liveStateRepository.findById(watchId).ifPresent(liveStateRepository::delete);
        actuatorRepository.delete(watchActuator);
        log.info("Smart watch {} deleted with {} delivery(ies), {} event(s) and {} audio clips",
                watchId,deliveries,events,clips);
        eventPublisher.publishEvent(SessionRevocationEvent.of(watchId.toString(),"smart watch deleted"));
    }

    @Transactional(readOnly = true)
    public WatchLiveStateResponse liveState(UUID watchId){
        requireWatch(watchId);
        return WatchLiveStateResponse.of(liveStateRepository.findById(watchId).orElseGet(()-> new WatchLiveState(watchId)));
    }

    @Transactional(readOnly = true)
    public Page<WatchEventResponse>events(UUID watchId,Pageable pageable){
        requireWatch(watchId);
        return eventRepository.findByWatchId(watchId,pageable).map(WatchEventResponse::of);
    }
    private void applyLinks(SmartWatchActuator watchActuator, SmartWatchActuatorData data){
        watchActuator.setZone(data.zoneId() == null ? null : zoneService.requireZone(data.zoneId()));
        if (data.wearerUserId() != null && !userRepository.existsById(data.wearerUserId())){
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT,"wearer_user_id "+data.wearerUserId()+" does not exist");
        }
    }
    @Transactional(readOnly = true)
    public SmartWatchActuator requireWatch(UUID watchId){
        if (watchId == null){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"smart watch id is required");
        }
        return actuatorRepository.findById(watchId).orElseThrow(()-> new SmartWatchNotFoundException(watchId));
    }
}
