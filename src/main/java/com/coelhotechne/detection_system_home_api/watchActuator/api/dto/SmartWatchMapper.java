package com.coelhotechne.detection_system_home_api.watchActuator.api.dto;

import com.coelhotechne.detection_system_home_api.watchActuator.domain.SmartWatchActuator;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

@Component
public class SmartWatchMapper {

    public void apply(SmartWatchActuator entity, SmartWatchActuatorData data){
        Objects.requireNonNull(data, "Request cannot be null");
        entity.rename(data.deviceName());
        entity.setDeviceClass(data.deviceClass());
        entity.setManufacturer(trimToNull(data.manufacturer()));
        entity.setModel(trimToNull(data.model()));
        entity.setFirmwareVersion(trimToNull(data.firmwareVersion()));
        entity.setHardwareRevision(trimToNull(data.hardwareRevision()));
        entity.setBatteryLevel(data.batteryLevel());
        entity.setConnectivity(new HashSet<>(data.connectivity()));
        entity.setCapabilities(new HashSet<>(data.capabilities()));
        entity.setSamplingIntervalMs(data.samplingIntervalMs());
        entity.setDataProtocolVersion(trimToNull(data.dataProtocolVersion()));
        entity.setRawDataSupported(Boolean.TRUE.equals(data.rawDataSupported()));
        entity.setStatus(data.status() == null || data.status());
        entity.setWearerUserId(data.wearerUserId());
        entity.setCanAcknowledgeAlerts(data.canAcknowledgeAlerts() == null || data.canAcknowledgeAlerts());
        entity.setCanResolveAlerts(Boolean.TRUE.equals(data.canResolveAlerts()));
    }

    public SmartWatchActuatorResponse toResponse(SmartWatchActuator e){
        return new SmartWatchActuatorResponse(
                e.getUuid(),
                e.getVersion(),
                e.getCreatedBy(),
                e.getLastModifiedBy(),
                e.getCreatedAt(),
                e.getUpdatedAt(),
                e.getDeviceName(),
                e.getSerialNumber(),
                e.getDeviceClass(),
                e.getManufacturer(),
                e.getModel(),
                e.getFirmwareVersion(),
                e.getHardwareRevision(),
                e.getPowerSupply(),
                e.getBatteryLevel(),
                copyOf(e.getConnectivity()),
                copyOf(e.getCapabilities()),
                e.getSamplingIntervalMs(),
                e.getDataProtocolVersion(),
                e.isRawDataSupported(),
                e.getStatus(),
                e.getLastCommunication(),
                e.getControllerNodeId(),
                e.getCoupledAt(),
                e.zoneId(),
                e.getZone() == null ? null : e.getZone().getName(),
                e.getWearerUserId(),
                e.isCanAcknowledgeAlerts(),
                e.isCanResolveAlerts()
        );
    }

    private static <T> Set<T>copyOf(Set<T> source){
        return source == null ? Set.of() : Set.copyOf(source);
    }

    private static String trimToNull(String value){
        if (value == null){
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
