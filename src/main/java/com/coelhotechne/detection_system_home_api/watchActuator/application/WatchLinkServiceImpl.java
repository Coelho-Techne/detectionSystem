package com.coelhotechne.detection_system_home_api.watchActuator.application;


import com.coelhotechne.detection_system_home_api.alert.application.AlertService;
import com.coelhotechne.detection_system_home_api.alert.domain.Alert;
import com.coelhotechne.detection_system_home_api.alert.domain.enums.AlertStatus;
import com.coelhotechne.detection_system_home_api.alert.infrastructure.AlertRepository;
import com.coelhotechne.detection_system_home_api.watchActuator.api.dto.link.*;
import com.coelhotechne.detection_system_home_api.watchActuator.config.WatchLinkProperties;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.*;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchAlertDeliveryStatus;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchAlertResponseAction;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchAudioDirection;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchEventType;
import com.coelhotechne.detection_system_home_api.watchActuator.event.WatchAlertResponded;
import com.coelhotechne.detection_system_home_api.watchActuator.event.WatchEventRecorded;
import com.coelhotechne.detection_system_home_api.watchActuator.exceptions.SmartWatchNotFoundException;
import com.coelhotechne.detection_system_home_api.watchActuator.exceptions.WatchLinkException;
import com.coelhotechne.detection_system_home_api.watchActuator.infrastructure.*;
import com.coelhotechne.detection_system_home_api.zone.domain.Zone;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.function.IntPredicate;
import java.util.stream.Collectors;

@Log4j2
@Service
@RequiredArgsConstructor
public class WatchLinkServiceImpl implements WatchLinkService {
    static final Set<WatchAlertDeliveryStatus> PENDING = EnumSet.of(WatchAlertDeliveryStatus.QUEUED,WatchAlertDeliveryStatus.DELIVERED);
    static final Set<WatchAlertDeliveryStatus> OPEN = EnumSet.complementOf(EnumSet.of(WatchAlertDeliveryStatus.CLOSED));

    private final Clock clock;
    private final AlertService alertService;
    private final WatchLinkProperties properties;
    private final AlertRepository alertRepository;
    private final SmartWatchActuatorRepository repository;
    private final ApplicationEventPublisher eventPublisher;
    private final WatchEventRepository watchEventRepository;
    private final WatchAudioClipRepository audioClipRepository;
    private final WatchLiveStateRepository liveStateRepository;
    private final WatchAlertDeliveryRepository deliveryRepository;

    @Override
    @Transactional
    public WatchHeartbeatResponse heartbeat(UUID watchId, WatchHeartbeatRequest r) {
        SmartWatchActuator watch = requireActive(watchId);
        Instant now = clock.instant();
        checkWindow(watchId,"heartbeat",0,r.recordedAt(),now);

        WatchLiveState liveState = liveStateRepository.findById(watchId).orElseGet(()-> new WatchLiveState(watchId));
        Integer previousHeartRate = liveState.getHeartRateBpm();
        Integer previousSpo2 = liveState.getSpo2Percent();
        Boolean previousInside = insideZone(watch.getZone(),liveState.getLatitude(),liveState.getLongitude(),liveState.getLocationAccuracyM());

        boolean applied = liveState.apply(new WatchLiveState.Snapshot(r.recordedAt(),
                r.batteryPercent(),
                r.charging(),
                r.worn(),
                r.doNotDisturb(),
                r.heartRateBpm(),
                r.spo2Percent(),
                r.skinTemperatureC(),
                r.stepsToday(),
                r.latitude(),
                r.longitude(),
                r.locationAccuracyM(),
                r.rssiDbm(),
                trimToNull(r.firmwareVersion())),now);
        liveStateRepository.save(liveState);
        if (applied){
            if (!Boolean.FALSE.equals(r.worn())){
                crossed(watch,previousHeartRate,r.heartRateBpm(),this::heartRateOutOfBand,
                        WatchEventType.HEART_RATE_ABNORMAL,
                        WatchEventType.HEART_RATE_NORMAL,
                        "heart rate %s bpm (allowed %d..%d)".formatted(r.heartRateBpm(),properties.heartRateMin(),properties.heartRateMax()),r.recordedAt(),now,r);
                crossed(watch,previousSpo2,r.spo2Percent(),v -> v < properties.spo2Min(),
                        WatchEventType.SPO2_LOW,
                        WatchEventType.SPO2_NORMAL,"Sp02 %s%% (minimum %d%%)".formatted(r.spo2Percent(),properties.spo2Min()),r.recordedAt(),now,r);
            }
            Boolean inside = insideZone(watch.getZone(),r.latitude(),r.longitude(),r.locationAccuracyM());
            if (inside != null && !inside.equals(previousInside) && !(previousInside == null && inside)){
                record(watch,inside ? WatchEventType.GEOFENCE_ENTER : WatchEventType.GEOFENCE_EXIT,(inside ? "back inside zone ":"left zone ")+ watch.getZone().getName(),
                        r.recordedAt(),now,r.latitude(),r.longitude(),r.heartRateBpm());
            }
        }
        repository.touchLastCommunication(watchId, LocalDateTime.now(clock));
        return new WatchHeartbeatResponse(watchId,now,watch.getSamplingIntervalMs(),deliveryRepository.countByWatchIdAndStatusIn(watchId,PENDING),
                audioClipRepository.countByWatchIdAndDirectionAndPlayedAtIsNullAndExpiresAtAfter(watchId,WatchAudioDirection.TO_WATCH,now),applied);
    }

    @Override
    @Transactional
    public WatchIngestResponse ingestEvents(UUID watchId, WatchEventBatchRequest batchRequest){
        SmartWatchActuator watchActuator =  requireActive(watchId);

        Instant now = clock.instant();
        List<WatchEventItem> items = batchRequest.events();

        for (int i = 0; i< items.size(); i++){
            WatchEventItem e = items.get(i);
            checkWindow(watchId,"events",i,e.occurredAt(),now);
            if (e.audioClipId() != null && audioClipRepository.findByUuidAndWatchId(e.audioClipId(),watchId)
                    .filter(c -> c.getDirection() == WatchAudioDirection.FROM_WATCH).isEmpty()){
                throw WatchLinkException.outOfWindow(watchId,"events",i,"audio_clip_id is not an audio by this watch");
            }
        }
        Map<UUID,WatchEventItem> unique = new LinkedHashMap<>();
        items.forEach(e->unique.putIfAbsent(e.eventId(),e));
        Set<UUID> existing = new HashSet<>(watchEventRepository.findExistingEventIds(watchId,unique.keySet()));
        List<WatchEventItem> fresh = unique.values().stream()
                .filter(e-> !existing.contains(e.eventId()))
                .sorted(Comparator.comparing(WatchEventItem::occurredAt))
                .toList();

        List<WatchEvent> saved = watchEventRepository.saveAll(fresh.stream().map(e-> new WatchEvent(
                watchId,
                e.eventId(),
                e.type(),
                e.occurredAt(),
                now,
                trimToNull(e.message()),
                e.latitude(),
                e.longitude(),
                e.heartRateBpm(),
                e.audioClipId())).toList());

        if (!saved.isEmpty()){
            WatchLiveState live = liveStateRepository.findById(watchId).orElseGet(()-> new WatchLiveState(watchId));
            saved.forEach(live::apply);
            liveStateRepository.save(live);
            saved.forEach(e->publish(watchActuator,e));
        }

        repository.touchLastCommunication(watchId,LocalDateTime.now(clock));
        return new WatchIngestResponse(watchId,saved.size(),items.size() - saved.size(),now);
    }

    @Override
    @Transactional
    public List<WatchInboxItem>inbox(UUID watchId, boolean pendingOnly){
        SmartWatchActuator watchActuator = requireActive(watchId);
        Instant now = clock.instant();
        List<WatchAlertDelivery> deliveries = deliveryRepository.findByWatchIdAndStatusInOrderByQueuedAtDesc(watchId,
                pendingOnly ? PENDING : OPEN, PageRequest.of(0,properties.inboxLimit()));
        Map<UUID, Alert> alerts =  alertRepository
                .findAllById(deliveries.stream().map(WatchAlertDelivery::getAlertId).toList())
                .stream().collect(Collectors.toMap(Alert::getUuid, Function.identity()));
        List<WatchInboxItem> items = new ArrayList<>();
        for (WatchAlertDelivery d : deliveries){
            Alert alert = alerts.get(d.getAlertId());
            if (alert == null){
                continue;
            }
            d.markDelivered(now);
        List<UUID> audio = audioClipRepository.findByWatchIdAndAlertIdAndDirection(watchId,
                        alert.getUuid(),
                        WatchAudioDirection.TO_WATCH)
                .stream().map(c->c.getUuid()).toList();
        items.add(new WatchInboxItem(alert.getUuid()
                ,alert.getTitle(),
                alert.getDescription(),
                alert.getSeverity(),
                alert.getCategory(),
                alert.getStatus(),
                alert.getZone() == null ? null : alert.getZone().getUuid(),
                alert.getZone() == null ? null : alert.getZone().getName(),
                alert.getLastOccurredAt(),
                d.getStatus(),
                d.getQueuedAt(),
                d.getResponseAction(),
                WatchAlertProfile.of(d.getSeverity()),
                        audio,
                        allowedResponses(watchActuator,alert)));
        }
        return items;
    }
    @Override
    @Transactional
    public void receipt(UUID watchId, UUID alertId,WatchAlertReceiptRequest.Receipt receipt){
        requireActive(watchId);
        WatchAlertDelivery d = requireDelivery(watchId,alertId);
        Instant now = clock.instant();
        if (receipt == WatchAlertReceiptRequest.Receipt.SEEN){
            d.markSeen(now);
        }else {
            d.markDelivered(now);
        }
    }

    @Override
    @Transactional
    public WatchAlertResponseResult respond(UUID watchId, UUID alertId,WatchAlertResponseRequest request){
        SmartWatchActuator watchActuator = requireActive(watchId);
        WatchAlertDelivery delivery = requireDelivery(watchId,alertId);
        WatchAlertResponseAction action = request.responseAction();
        if (delivery.getStatus() == WatchAlertDeliveryStatus.CLOSED){
            throw new WatchLinkException(HttpStatus.CONFLICT,"Alert already closed", "Alert "+alertId+" was already resolved or cleared",watchId);
        }
        if (action.acknowledges() && !watchActuator.isCanAcknowledgeAlerts()){
            throw WatchLinkException.notAllowed(watchId,"This watch is not allowed to acknowledge alerts");
        }
        if (action.resolves() && !watchActuator.isCanResolveAlerts()){
            throw WatchLinkException.notAllowed(watchId,"This watch is not allowed to resolve alerts");
        }
        if (request.audioClipId() != null && audioClipRepository.findByUuidAndWatchId(request.audioClipId(),watchId)
                .filter(c -> c.getDirection() == WatchAudioDirection.FROM_WATCH).isEmpty()){
            throw WatchLinkException.audioNotFound(watchId,request.audioClipId());
        }
        Alert alert = alertRepository.findById(alertId).orElseThrow(()-> WatchLinkException.alertNotDelivered(watchId,alertId));
        String actor = watchActuator.actorName();
        AlertStatus status = alert.getStatus();
        if (action.acknowledges() && status == AlertStatus.TRIGGERED){
            status = alertService.acknowledge(alertId,actor,null).status();
        }else if (action.resolves() && status.isOpen()){
            String note = action == WatchAlertResponseAction.FALSE_ALARM ? "FALSE_ALARM (via "+actor+")"+(blank(request.note())? "":": "+request.note().trim()) : request.note();
            status = alertService.resolve(alertId,actor,note,null).status();
        }

        Instant now = clock.instant();
        delivery.respond(action,request.note(),request.audioClipId(),now);
        if (action.helpOperator()){
            record(watchActuator,WatchEventType.HELP_REQUESTED,"help requested on alert "+ alertId+(blank(request.note())?"":": "+request.note().trim())
                    ,now,now,null,null,null);
        }
        if (!status.isOpen()){
            delivery.close(now);
        }
        log.info("Alert {} answered by {}: {}",alertId,actor,action);
        eventPublisher.publishEvent(new WatchAlertResponded(watchId,
                watchActuator.getDeviceName(),
                watchActuator.getWearerUserId(),
                alertId,
                action,
                trimToNull(request.note()),
                request.audioClipId(),
                now
        ));
        return new WatchAlertResponseResult(alertId,action,status, delivery.getStatus(),now);
    }

    //::::::::::::::::::::::::::::::::::::::::::::::::::::::::::::::::::::::::::::

    private boolean heartRateOutOfBand(int bpm){
        return bpm < properties.heartRateMin() || bpm > properties.heartRateMax();
    }

    private WatchAlertDelivery requireDelivery(UUID watchId,UUID alertId){
        return deliveryRepository.findByWatchIdAndAlertId(watchId,alertId).orElseThrow(()-> WatchLinkException.alertNotDelivered(watchId,alertId));
    }

    private void crossed(SmartWatchActuator watchActuator, Integer previous, Integer current,
                         IntPredicate abnormal,
                         WatchEventType raise,
                         WatchEventType clear,
                         String message,
                         Instant at,
                         Instant now,
                         WatchHeartbeatRequest request){

        if (current == null || current == 0){
            return;
        }

        boolean wasAbnormal = previous !=null && previous != 0 && abnormal.test(previous);
        boolean isAbnormal = abnormal.test(current);
        if (isAbnormal && !wasAbnormal){
            record(watchActuator,raise,message,at, now,request.latitude(),request.longitude(),request.heartRateBpm());
        }else if (!isAbnormal && wasAbnormal){
            record(watchActuator,clear,message,at,now,request.latitude(),request.longitude(),request.heartRateBpm());
        }
    }

    private static List<WatchAlertResponseAction>allowedResponses(SmartWatchActuator watchActuator, Alert alert){
        if (!alert.getStatus().isOpen()){
            return List.of();
        }
        List<WatchAlertResponseAction>allowed = new ArrayList<>();
        for (WatchAlertResponseAction a : WatchAlertResponseAction.values()){
            if ((a.acknowledges() && !watchActuator.isCanAcknowledgeAlerts())||(a.resolves() && !watchActuator.isCanResolveAlerts())){
                continue;
            }
            allowed.add(a);
        }
        return allowed;
    }

    private void record(SmartWatchActuator watchActuator,
                        WatchEventType type,
                        String message,
                        Instant at,
                        Instant now,
                        Double latitude,
                        Double longitude,
                        Integer heartRate){

        WatchEvent event = watchEventRepository.save(new WatchEvent(watchActuator.getUuid(),
                UUID.randomUUID(),
                type,
                at,
                now,
                message,
                latitude,
                longitude,
                heartRate,
                null));
        publish(watchActuator,event);

    }

    private void publish(SmartWatchActuator watchActuator, WatchEvent event){
        eventPublisher.publishEvent(new WatchEventRecorded(watchActuator.getUuid(),
                watchActuator.getDeviceName(),
                watchActuator.zoneId(),
                event.getEventType(),
                event.getMessage(),
                event.getOccurredAt()));
    }

    Boolean insideZone(Zone zone, Double latitude,Double longitude,Double accuracy){
        if (zone == null || latitude == null || longitude == null ||
                zone.getCenterLatitude() == null || zone.getCenterLongitude() == null || zone.getRadiusMeters() == null){
            return null;
        }
        double distance =haversineMeters(zone.getCenterLatitude().doubleValue(),zone.getCenterLongitude().doubleValue(),latitude,longitude);
        double slack = properties.geofenceMargin() + (accuracy == null ? 0 : accuracy);
        return distance <= zone.getRadiusMeters() + slack;
    }

    static double haversineMeters(double lat1,double long1, double lat2, double long2){
        double r = 6_371_000d;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(long2 - long1);
        double a = Math.sin(dLat / 2)* Math.sin(dLat/2)+ Math.cos(Math.toRadians(lat1))*Math.cos(Math.toRadians(lat2))*Math.sin(dLon / 2)* Math.sin(dLon/2);
        return 2 * r * Math.asin(Math.min(1,Math.sqrt(a)));
    }

    private void checkWindow(UUID watchId, String field, int index, Instant at, Instant now){
        if (at.isAfter(now.plus(properties.maxClockSkew()))){
            throw WatchLinkException.outOfWindow(watchId,field, index,"timestamp is more than "+ properties.maxClockSkew() + " in the future (check the watch clock)");
        }
        if (at.isBefore(now.minus(properties.maxBackfill()))){
            throw  WatchLinkException.outOfWindow(watchId, field, index, "timestamp is older than "+properties.maxBackfill());
        }
    }

    SmartWatchActuator requireActive(UUID watchId){
        SmartWatchActuator watch = repository.findById(watchId).orElseThrow(()-> new SmartWatchNotFoundException(watchId));
        if (!watch.isActive()){
            throw  WatchLinkException.inactive(watchId);
        }

        return watch;
    }

    private static boolean blank(String v){
        return v == null || v.isBlank();
    }

    private static String trimToNull(String value){
        if (value == null){
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
