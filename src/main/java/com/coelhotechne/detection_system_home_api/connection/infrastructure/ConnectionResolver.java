package com.coelhotechne.detection_system_home_api.connection.infrastructure;

import com.coelhotechne.detection_system_home_api.connection.domain.Connection;
import com.coelhotechne.detection_system_home_api.connection.domain.ConnectionParams;
import com.coelhotechne.detection_system_home_api.connection.domain.enums.ApplicationProtocol;

public interface ConnectionResolver {
    boolean supports(ApplicationProtocol protocol);
    Connection resolve(ConnectionParams params);
}
