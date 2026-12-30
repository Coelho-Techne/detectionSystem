package com.coelhotechne.detection_system_home_api.cluster.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.*;

@Configuration
@EnableConfigurationProperties(ClusterProperties.class)
public class ClusterConfig {
    @Bean
    public CloudEnvironment cloudEnvironment(ClusterProperties properties){
        return CloudEnvironment.detect(properties.cloud(),System.getenv(), Files.exists(Path.of("/.dockerenv")));
    }
}
