package com.coelhotechne.detection_system_home_api.cam.application.auth;

import com.coelhotechne.detection_system_home_api.cam.api.dto.auth.CamAuthResponse;
import com.coelhotechne.detection_system_home_api.globalClass.security.IssuedAccessKeyResponse;

import java.util.UUID;
public interface CamAuthService {
    CamAuthResponse authenticate(UUID camId, String presentedAccessKey);
    void requireValidAccessKey(UUID camId, String presentedAccessKey);

    IssuedAccessKeyResponse issueAccessKey(UUID camId);
}