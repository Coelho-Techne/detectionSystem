package com.coelhotechne.detection_system_home_api.sensor.mqtt;

import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;

@Log4j2
@Component
public class MqttDeadLetterStore {
    private final Path directory;
    private final Clock clock;
    private final boolean enabled;

    public MqttDeadLetterStore(SensorMqttProperties properties, Clock clock){
        this.enabled = !properties.deadLetterDir().isBlank() && !SensorMqttProperties.MEMORY_PERSISTENCE.equalsIgnoreCase(properties.deadLetterDir());
        this.directory = enabled ? Path.of(properties.deadLetterDir()) : null;
        this.clock = clock;
    }

    public synchronized  void store(String topic, byte[] payload, String reason){
        Instant now = clock.instant();
        if (!enabled){
            log.error("MQTT message on {} discarded ({}); dead-letter disabled",topic,reason);
            return;
        }
        String line = now + "\t"+sanitize(topic) + "\t"+
                sanitize(reason) + "\t" +
                Base64.getEncoder().encodeToString(payload) + System.lineSeparator();
        Path file = directory.resolve("mqtt-dead-letter-"+now.atZone(ZoneOffset.UTC).toLocalDate()+".log");
        try {
            Files.createDirectories(directory);
            Files.writeString(file,line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            log.error("MQTT message on {} saved to {} ({})",topic,file,reason);
        }catch (IOException ex){
            log.error("MQTT message on {} could  not be saved to dead-letter ({}); payload base64={}",topic,reason,Base64.getEncoder().encodeToString(payload),ex);
        }
    }

    private static String sanitize(String s) {
        return s == null ? "" : s.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ');
    }
}
