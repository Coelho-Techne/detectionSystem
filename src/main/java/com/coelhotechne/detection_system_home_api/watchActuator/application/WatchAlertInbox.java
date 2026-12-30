package com.coelhotechne.detection_system_home_api.watchActuator.application;

import com.coelhotechne.detection_system_home_api.alert.event.AlertChangedEvent;
import com.coelhotechne.detection_system_home_api.alert.notification.AlertChannel;
import com.coelhotechne.detection_system_home_api.alert.notification.AlertNotification;
import com.coelhotechne.detection_system_home_api.device.domain.Device;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.SmartWatchActuator;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.WatchAlertDelivery;
import com.coelhotechne.detection_system_home_api.watchActuator.infrastructure.SmartWatchActuatorRepository;
import com.coelhotechne.detection_system_home_api.watchActuator.infrastructure.WatchAlertDeliveryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Log4j2
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@RequiredArgsConstructor
public class WatchAlertInbox implements AlertChannel {
    private final Clock clock;
    private final WatchAlertDeliveryRepository deliveryRepository;
    private final SmartWatchActuatorRepository watchActuatorRepository;

    @Override
    public String name() {
        return "watch-inbox";
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void broadcast(AlertNotification notification){
        AlertChangedEvent.Change change = notification.changedEvent();
        if (change != AlertChangedEvent.Change.RESOLVED && change != AlertChangedEvent.Change.CLEARED){
            return;
        }
        Instant now = clock.instant();
        deliveryRepository.findByAlertId(notification.alertId()).forEach(d -> d.close(now));
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void deliver(AlertNotification notification, List<Device> recipients) {
        List<UUID> ids = recipients.stream().map(Device::getUuid).toList();
        List<UUID> watchIds = watchActuatorRepository.findAllById(ids).stream()
                .filter(SmartWatchActuator::isActive)
                .map(SmartWatchActuator::getUuid)
                .toList();
        if (watchIds.isEmpty()){
            return;
        }
        Instant now = clock.instant();
        Map<UUID, WatchAlertDelivery>existing = deliveryRepository
                .findByWatchIdInAndAlertId(watchIds,notification.alertId())
                .stream().collect(Collectors.toMap(WatchAlertDelivery::getWatchId, Function.identity()));
        for (UUID watchId : watchIds){
            WatchAlertDelivery d = existing.get(watchId);
            if (d == null){
                deliveryRepository.save(new WatchAlertDelivery(watchId, notification.alertId(),notification.severity(),now));
            }else {
                d.requeue(notification.severity(),now);
            }
        }

        log.debug("Alert {} queued for {} watch(es)",notification.alertId(),watchIds.size());
    }
}
