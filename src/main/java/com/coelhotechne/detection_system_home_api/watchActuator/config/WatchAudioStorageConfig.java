package com.coelhotechne.detection_system_home_api.watchActuator.config;

import com.coelhotechne.detection_system_home_api.watchActuator.infrastructure.WatchAudioContentRepository;
import com.coelhotechne.detection_system_home_api.watchActuator.infrastructure.audio.DatabaseWatchAudioStorage;
import com.coelhotechne.detection_system_home_api.watchActuator.infrastructure.audio.FileSystemWatchAudioStorage;
import com.coelhotechne.detection_system_home_api.watchActuator.infrastructure.audio.InMemoryWatchAudioStorage;
import com.coelhotechne.detection_system_home_api.watchActuator.infrastructure.audio.WatchAudioStorage;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

import java.nio.file.Path;

@Configuration
public class WatchAudioStorageConfig {
    private final WatchAudioContentRepository contentRepository;
    private final PlatformTransactionManager transactionManager;

    public WatchAudioStorageConfig(WatchAudioContentRepository contentRepository,
                                   PlatformTransactionManager transactionManager){
        this.contentRepository = contentRepository;
        this.transactionManager = transactionManager;
    }

    @Bean
    public WatchAudioStorage watchAudioStorage(WatchLinkProperties properties){
        if ("memory".equalsIgnoreCase(properties.audioStorageDir())){
            return new InMemoryWatchAudioStorage();
        }if ("database".equalsIgnoreCase(properties.audioStorageDir())){
            return new DatabaseWatchAudioStorage(contentRepository,transactionManager);
        }
        return new FileSystemWatchAudioStorage(Path.of(properties.audioStorageDir()));
    }
}
