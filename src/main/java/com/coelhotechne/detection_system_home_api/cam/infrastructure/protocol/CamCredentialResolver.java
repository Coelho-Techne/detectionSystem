package com.coelhotechne.detection_system_home_api.cam.infrastructure.protocol;

public interface CamCredentialResolver {
    RtspCredentials resolve(String credentialRef,String targetHost);
}

