package com.coelhotechne.detection_system_home_api.security.config.device;

import com.coelhotechne.detection_system_home_api.globalClass.security.AccessKeyHasher;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.SmartWatchActuator;
import com.coelhotechne.detection_system_home_api.watchActuator.infrastructure.SmartWatchActuatorRepository;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Component
@RequiredArgsConstructor
public class WatchDeviceAuthenticationProvider implements AuthenticationProvider {

    private final AccessKeyHasher hasher;
    private final SmartWatchActuatorRepository repository;
    public static  final String AUTHORITY = "DEVICE_SMART_WATCH";

    @Override
    @Transactional(readOnly = true)
    public @Nullable Authentication authenticate(Authentication authentication) throws AuthenticationException {
        WatchDeviceAuthenticationToken token = (WatchDeviceAuthenticationToken) authentication;
        UUID watchId = token.getDeviceId();
        String accessKey = (String)token.getCredentials();
        SmartWatchActuator watchActuator = repository.findById(watchId)
                .filter(SmartWatchActuator::isActive)
                .filter(w -> accessKey != null && hasher.matches(accessKey,w.getAccessKey()))
                .orElseThrow(()-> new BadCredentialsException("Invalid access key for smart watch "+watchId));
        return new WatchDeviceAuthenticationToken("WATCH:" +watchActuator.getUuid(),watchActuator.getUuid(), List.of(new SimpleGrantedAuthority(AUTHORITY)));
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return WatchDeviceAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
