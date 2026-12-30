package com.coelhotechne.detection_system_home_api.security.config.device;

import org.springframework.security.core.GrantedAuthority;

import java.util.Collection;
import java.util.UUID;

public class WatchDeviceAuthenticationToken extends DeviceAuthenticationToken {

    public WatchDeviceAuthenticationToken(UUID watchId,String accessKey){
        super(watchId,accessKey);
    }

    public WatchDeviceAuthenticationToken(Object principal, UUID watchId, Collection<? extends GrantedAuthority>authorities){
        super(principal,watchId,authorities);
    }
}
