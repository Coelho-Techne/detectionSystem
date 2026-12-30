package com.coelhotechne.detection_system_home_api.device.application.auth;


import com.coelhotechne.detection_system_home_api.device.api.dto.auth.DeviceAuthResponse;
import com.coelhotechne.detection_system_home_api.globalClass.security.IssuedAccessKeyResponse;

import java.util.Optional;
import java.util.UUID;

public interface DeviceAuthService {
    DeviceAuthResponse authenticate(UUID uuid, String providedAccessKey);
    boolean isValidAccessKey(UUID uuid,String providedKey);
    IssuedAccessKeyResponse rotateAccessKey(UUID uuid);
    Optional<String>activeKeyFingerprint(UUID uuid);
}
