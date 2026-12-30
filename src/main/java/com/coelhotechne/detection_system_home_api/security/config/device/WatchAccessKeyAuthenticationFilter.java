package com.coelhotechne.detection_system_home_api.security.config.device;

import org.springframework.security.authentication.AuthenticationManager;

import java.util.UUID;

public class WatchAccessKeyAuthenticationFilter extends DeviceAccessKeyAuthenticationFilter{
    public static final String PATH_PREFIX = "/api/v1/watch-link/";
    public WatchAccessKeyAuthenticationFilter(AuthenticationManager authenticationManager){
        super(authenticationManager,PATH_PREFIX);
    }
    @Override
    protected DeviceAuthenticationToken buildToken(UUID deviceId, String accessKey) {
        return new WatchDeviceAuthenticationToken(deviceId,accessKey);
    }
}
