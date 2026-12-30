package com.coelhotechne.detection_system_home_api.serverCoupling.security;

import com.coelhotechne.detection_system_home_api.security.ratelimit.AuthRateLimitFilter;
import com.coelhotechne.detection_system_home_api.security.ratelimit.AuthRateLimiter;
import com.coelhotechne.detection_system_home_api.serverCoupling.application.SystemNodeAuthenticator;
import com.coelhotechne.detection_system_home_api.serverCoupling.application.SystemNodePrincipal;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.NonNull;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Optional;
import java.util.UUID;

public class SystemNodeAuthenticationFilter extends OncePerRequestFilter {
    public static final String PATH_PREFIX = "/api/v1/node-link/";
    public static final String NODE_ID_HEADER = "X-Node-Id";
    public static final String NODE_KEY_HEADER = "X-Node-Key";

    private final SystemNodeAuthenticator authenticator;
    private final AuthRateLimiter rateLimiter;

    public SystemNodeAuthenticationFilter(SystemNodeAuthenticator authenticator){
        this(authenticator,null);
    }

    public SystemNodeAuthenticationFilter(SystemNodeAuthenticator authenticator, AuthRateLimiter rateLimiter){
        this.authenticator = authenticator;
        this.rateLimiter = rateLimiter;
    }

    @Override
    protected boolean shouldNotFilter(@NonNull HttpServletRequest request){
        return !request.getRequestURI().substring(request.getContextPath().length()).startsWith(PATH_PREFIX);
    }


    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        String id = request.getHeader(NODE_ID_HEADER);
        String key = request.getHeader(NODE_KEY_HEADER);
        if(id != null && key != null && SecurityContextHolder.getContext().getAuthentication() == null){
            String ip = request.getRemoteAddr();
            if(rateLimiter != null && rateLimiter.isKeyLocked(ip)){
                AuthRateLimitFilter.tooManyRequests(response);
                return;
            }

            UUID nodeId = parse(id);
            Optional<SystemNodePrincipal>principal = nodeId == null ? Optional.empty() : authenticator.authenticate(nodeId,key);
            if (principal.isPresent()){
                SecurityContextHolder.getContext().setAuthentication(new SystemNodeAuthenticationToken(principal.get()));
            } else if (rateLimiter != null) {
                rateLimiter.recordKeyFailure(ip);
            }
        }
        filterChain.doFilter(request,response);
    }

    private static UUID parse(String value){
        try {
            return UUID.fromString(value.trim());
        }catch (IllegalArgumentException ex){
            return null;
        }
    }
}
