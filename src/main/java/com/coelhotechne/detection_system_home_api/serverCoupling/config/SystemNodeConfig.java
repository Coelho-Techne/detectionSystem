package com.coelhotechne.detection_system_home_api.serverCoupling.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(SystemNodeProperties.class)
public class SystemNodeConfig {
}
