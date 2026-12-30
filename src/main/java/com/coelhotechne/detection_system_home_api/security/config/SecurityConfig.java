package com.coelhotechne.detection_system_home_api.security.config;

import com.coelhotechne.detection_system_home_api.security.application.CustomUserDetailsService;
import com.coelhotechne.detection_system_home_api.security.config.device.*;
import com.coelhotechne.detection_system_home_api.security.domain.enums.Role;
import com.coelhotechne.detection_system_home_api.security.domain.jwt.JwtAuthenticationFilter;
import com.coelhotechne.detection_system_home_api.security.domain.jwt.JwtTokenProvider;
import com.coelhotechne.detection_system_home_api.security.ratelimit.AuthRateLimitFilter;
import com.coelhotechne.detection_system_home_api.security.ratelimit.AuthRateLimiter;
import com.coelhotechne.detection_system_home_api.serverCoupling.application.SystemNodeAuthenticator;
import com.coelhotechne.detection_system_home_api.serverCoupling.security.SystemNodeAuthenticationFilter;
import jakarta.servlet.DispatcherType;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.util.List;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {
    private final AuthRateLimiter limiter;
    private final JwtTokenProvider jwtTokenProvider;
    private final CustomUserDetailsService userDetailsService;
    private final SystemNodeAuthenticator systemNodeAuthenticator;
    private final CamDeviceAuthenticationProvider camDeviceAuthenticationProvider;
    private final WatchDeviceAuthenticationProvider watchDeviceAuthenticationProvider;
    private final SensorDeviceAuthenticationProvider sensorDeviceAuthenticationProvider;

    @Value("${springdoc.api-docs.enabled:false}")
    private boolean apiDocsEnabled;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationProvider authenticationProvider) {
        return new ProviderManager(List.of(
                authenticationProvider,
                camDeviceAuthenticationProvider,
                watchDeviceAuthenticationProvider   ,
                sensorDeviceAuthenticationProvider
        ));
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,  AuthenticationManager authenticationManager) throws Exception {
        JwtAuthenticationFilter jwtFilter = new JwtAuthenticationFilter(jwtTokenProvider,userDetailsService);
        CamAccessKeyAuthenticationFilter camDeviceFilter = new CamAccessKeyAuthenticationFilter(authenticationManager);
        camDeviceFilter.withRateLimiter(limiter);
        SensorAccessKeyAuthenticationFilter sensorDeviceFilter = new SensorAccessKeyAuthenticationFilter(authenticationManager);
        sensorDeviceFilter.withRateLimiter(limiter);
        SystemNodeAuthenticationFilter systemNodeFilter= new SystemNodeAuthenticationFilter(systemNodeAuthenticator,limiter);
        WatchAccessKeyAuthenticationFilter watchDeviceFilter = new WatchAccessKeyAuthenticationFilter(authenticationManager);
        watchDeviceFilter.withRateLimiter(limiter);
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .cors(Customizer.withDefaults())
                .authorizeHttpRequests(auth -> {
                    auth.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                            .requestMatchers(HttpMethod.POST, "/api/v1/auth/login").permitAll()
                            .requestMatchers(HttpMethod.POST,"/api/v1/cam/*/auth", "/api/v1/sensor/*/auth").permitAll()
                            .requestMatchers(HttpMethod.POST,"/api/v1/device/*/authenticate").permitAll()
                            .requestMatchers(HttpMethod.POST,"/api/v1/agent/*/heartbeat").permitAll()
                            .requestMatchers("/ws","/ws/**").permitAll()
                            .requestMatchers(HttpMethod.GET,"/actuator/health","/actuator/health/**").permitAll()
                            .requestMatchers("/api/v1/cam/*/homologation/**", "/api/v1/sensor/*/homologation/**")
                            .hasAnyRole(Role.TECHNICIAN.name(), Role.ADMIN.name());

                    if (apiDocsEnabled) {
                        auth.requestMatchers("/swagger-ui.html","/swagger-ui/**", "/v3/api-docs/**").permitAll();
                    }

                    auth.anyRequest().authenticated();
                })
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .addFilterBefore(new AuthRateLimitFilter(limiter),UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(camDeviceFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(sensorDeviceFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(watchDeviceFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(systemNodeFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}

