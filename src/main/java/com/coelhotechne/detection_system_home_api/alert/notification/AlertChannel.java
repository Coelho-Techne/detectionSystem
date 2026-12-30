package com.coelhotechne.detection_system_home_api.alert.notification;

import com.coelhotechne.detection_system_home_api.device.domain.Device;

import java.util.List;

public interface AlertChannel {

    String name();

    default void broadcast(AlertNotification notificaion){}

    void deliver(AlertNotification notification, List<Device>recipients);
}
