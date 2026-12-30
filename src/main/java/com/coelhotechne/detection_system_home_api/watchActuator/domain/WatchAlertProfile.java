package com.coelhotechne.detection_system_home_api.watchActuator.domain;

import com.coelhotechne.detection_system_home_api.alert.domain.enums.Severity;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record WatchAlertProfile(
        Tone tone,
        String vibrationPattern,
        boolean overrideDoNotDisturb,
        boolean repeatUntilAcknowledged
) {
    public enum Tone{
        SILENT, CHIME, URGENT, SIREN
    }

    public static WatchAlertProfile of(Severity severity){
        if (severity== null){
            return new WatchAlertProfile(Tone.CHIME,"SHORT",false,false);
        }

        return switch (severity){
            case INFO -> new WatchAlertProfile(Tone.SILENT,"NONE",false,false);
            case LOW -> new WatchAlertProfile(Tone.CHIME,"SHORT",false,false);
            case MEDIUM -> new WatchAlertProfile(Tone.CHIME,"DOUBLE",false,false);
            case HIGH -> new WatchAlertProfile(Tone.URGENT,"LONG",true,true);
            case CRITICAL -> new WatchAlertProfile(Tone.SIREN,"CONTINUOUS",true,true);
        };
    }
}
