package com.coelhotechne.detection_system_home_api.cluster.bus;

public interface ClusterBusListener {
    void onMessage(byte[] payload);
}
