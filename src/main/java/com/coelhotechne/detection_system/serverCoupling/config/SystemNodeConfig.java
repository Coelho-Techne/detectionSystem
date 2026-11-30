package com.coelhotechne.detection_system.serverCoupling.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(SystemNodeProperties.class)
public class SystemNodeConfig {
}
