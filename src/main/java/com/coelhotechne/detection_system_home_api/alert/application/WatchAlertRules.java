package com.coelhotechne.detection_system_home_api.alert.application;

import com.coelhotechne.detection_system_home_api.alert.domain.AlertDecision;
import com.coelhotechne.detection_system_home_api.alert.domain.enums.AlertCategory;
import com.coelhotechne.detection_system_home_api.alert.domain.enums.AlertSourceType;
import com.coelhotechne.detection_system_home_api.alert.domain.enums.AlertType;
import com.coelhotechne.detection_system_home_api.alert.domain.enums.Severity;
import com.coelhotechne.detection_system_home_api.watchActuator.event.WatchEventRecorded;

import java.util.UUID;

public final class WatchAlertRules {

    private WatchAlertRules(){}

    public static AlertRuleOutcome forWatchEvent(WatchEventRecorded e){
        UUID id = e.watchId();
        String who = "Watch " + (e.watchName() == null ? id : e.watchName());
        String sos = key(id, AlertType.CONDITION_MET, "SOS");
        String fall = key(id, AlertType.ANOMALY_DETECTED, "FALL");
        String still = key(id, AlertType.ANOMALY_DETECTED, "NO_MOVEMENT");
        String heart = key(id, AlertType.THRESHOLD_EXCEEDED, "HEART_RATE");
        String spo2 = key(id, AlertType.THRESHOLD_BELOW, "SPO2");
        String wrist = key(id, AlertType.STATE_CHANGED, "WRIST");
        String battery = AlertDecision.key(AlertSourceType.DEVICE, id, AlertType.RESOURCE_LOW);
        String geofence = key(id, AlertType.STATE_CHANGED, "GEOFENCE");
        String sentinel = key(id, AlertType.CONDITION_MET, "SENTINEL_REQUEST");
        String recording = key(id, AlertType.CONDITION_MET, "AUDIO_REQUEST");
        String help = key(id, AlertType.CONDITION_MET, "HELP");

        return switch (e.eventType()) {
            case SOS -> raise(e, AlertCategory.SECURITY, AlertType.CONDITION_MET, Severity.CRITICAL, who + ": SOS", sos);
            case SOS_CANCELLED -> AlertRuleOutcome.clear(sos);
            case FALL_DETECTED -> raise(e, AlertCategory.SECURITY, AlertType.ANOMALY_DETECTED, Severity.CRITICAL, who + ": fall detected", fall);
            case FALL_CANCELLED -> AlertRuleOutcome.clear(fall);
            case NO_MOVEMENT -> raise(e, AlertCategory.SECURITY, AlertType.ANOMALY_DETECTED, Severity.HIGH, who + ": no movement", still);
            case MOVEMENT_RESUMED -> AlertRuleOutcome.clear(still);
            case HEART_RATE_ABNORMAL -> raise(e, AlertCategory.STATE, AlertType.THRESHOLD_EXCEEDED, Severity.HIGH, who + ": abnormal heart rate", heart);
            case HEART_RATE_NORMAL -> AlertRuleOutcome.clear(heart);
            case SPO2_LOW -> raise(e, AlertCategory.STATE, AlertType.THRESHOLD_BELOW, Severity.HIGH, who + ": low blood oxygen", spo2);
            case SPO2_NORMAL -> AlertRuleOutcome.clear(spo2);
            case OFF_WRIST -> raise(e, AlertCategory.STATE, AlertType.STATE_CHANGED, Severity.MEDIUM, who + ": removed from wrist", wrist);
            case ON_WRIST -> AlertRuleOutcome.clear(wrist);
            case LOW_BATTERY -> raise(e, AlertCategory.RESOURCE, AlertType.RESOURCE_LOW, Severity.MEDIUM, who + ": battery low", battery);
            case CRITICAL_BATTERY -> raise(e, AlertCategory.RESOURCE, AlertType.RESOURCE_LOW, Severity.HIGH, who + ": battery critical", battery);
            case BATTERY_OK -> AlertRuleOutcome.clear(battery);
            case GEOFENCE_EXIT -> raise(e, AlertCategory.SECURITY, AlertType.STATE_CHANGED, Severity.HIGH, who + ": left the zone", geofence);
            case GEOFENCE_ENTER -> AlertRuleOutcome.clear(geofence);
            case ACTIVATE_SENTINEL_SOLICITED -> raise(e, AlertCategory.SECURITY, AlertType.CONDITION_MET, Severity.HIGH, who + ": sentinel requested", sentinel);
            case ACTIVATE_SENTINEL_CANCELED -> AlertRuleOutcome.clear(sentinel);
            case RECORD_AUDIO_SOLICITED -> raise(e, AlertCategory.SECURITY, AlertType.CONDITION_MET, Severity.MEDIUM, who + ": audio recording requested", recording);
            case RECORD_AUDIO_CANCELED -> AlertRuleOutcome.clear(recording);
            case HELP_REQUESTED -> raise(e, AlertCategory.SECURITY, AlertType.CONDITION_MET, Severity.HIGH, who + ": help requested", help);
            case SEND_LOCATION, CANCEL_SEND_LOCATION, INFO -> AlertRuleOutcome.NONE;
        };
    }

    private static String key(UUID id,AlertType type,String qualifier){
        return AlertDecision.key(AlertSourceType.DEVICE,id,type,qualifier);
    }

    private static AlertRuleOutcome raise(WatchEventRecorded e,
                                          AlertCategory category,
                                          AlertType type,
                                          Severity severity,
                                          String title,
                                          String key){
        return AlertRuleOutcome.raise(new AlertDecision(category,type,severity, AlertSourceType.DEVICE,e.watchId(),
                e.zoneId(),null,title,e.message(),key,e.occurredAt()));
    }

}
