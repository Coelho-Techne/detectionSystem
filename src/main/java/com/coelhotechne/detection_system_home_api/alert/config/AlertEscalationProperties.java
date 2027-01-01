package com.coelhotechne.detection_system_home_api.alert.config;

import com.coelhotechne.detection_system_home_api.alert.domain.enums.Severity;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "alert.escalation")
public record AlertEscalationProperties (
        Boolean enabled,
        Severity minSeverity,
        Duration after,
        Duration repeatEvery,
        Integer maxLevel,
        Duration maxAge
){
    public AlertEscalationProperties{
        enabled = enabled == null || enabled;
        minSeverity = minSeverity != null ? minSeverity : Severity.HIGH;
        after = after != null ? after : Duration.ofMinutes(5);
        repeatEvery = repeatEvery != null ? repeatEvery : Duration.ofMinutes(10);
        maxLevel = maxLevel != null ? maxLevel : 3;
        maxAge = maxAge != null ? maxAge : Duration.ofHours(24);
        if (after.compareTo(Duration.ZERO)<= 0 || repeatEvery.compareTo(Duration.ZERO)<=0||maxLevel < 1){
            throw new IllegalArgumentException("alert.escalation: after, repeat-every and max-level must be positive");
        }
        if (maxAge.compareTo(after)<=0){
            throw new IllegalArgumentException("alert.escalation.max-age must be longer than alert.escalation.after");
        }
    }

}
