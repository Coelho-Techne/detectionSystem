package com.coelhotechne.detection_system_home_api.serverCoupling.security;

import com.coelhotechne.detection_system_home_api.serverCoupling.application.SystemNodePrincipal;
import org.jspecify.annotations.Nullable;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

public class SystemNodeAuthenticationToken extends AbstractAuthenticationToken {

    public static final String NODE_AUTHORITY = "SYSTEM_NODE";

    private final SystemNodePrincipal principal;

    public SystemNodeAuthenticationToken(SystemNodePrincipal principal){
        super(List.of(
                new SimpleGrantedAuthority(NODE_AUTHORITY),
                new SimpleGrantedAuthority(principal.role().authority())
        ));
        this.principal = principal;
        setAuthenticated(true);
    }

    @Override
    public @Nullable Object getCredentials() {
        return null;
    }

    @Override
    public SystemNodePrincipal getPrincipal() {
        return principal;
    }
}
