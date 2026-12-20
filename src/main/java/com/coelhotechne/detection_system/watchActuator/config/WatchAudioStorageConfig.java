package com.coelhotechne.detection_system.watchActuator.config;

import com.coelhotechne.detection_system.watchActuator.infrastructure.audio.FileSystemWatchAudioStorage;
import com.coelhotechne.detection_system.watchActuator.infrastructure.audio.InMemoryWatchAudioStorage;
import com.coelhotechne.detection_system.watchActuator.infrastructure.audio.WatchAudioStorage;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;

@Configuration
public class WatchAudioStorageConfig {

    @Bean
    public WatchAudioStorage watchAudioStorage(WatchLinkProperties properties){
        if ("memory".equalsIgnoreCase(properties.audioStorageDir())){
            return new InMemoryWatchAudioStorage();
        }
        return new FileSystemWatchAudioStorage(Path.of(properties.audioStorageDir()));
    }
}
