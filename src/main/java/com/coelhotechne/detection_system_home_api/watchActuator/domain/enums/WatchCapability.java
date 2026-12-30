package com.coelhotechne.detection_system_home_api.watchActuator.domain.enums;

import java.util.EnumSet;
import java.util.Set;

public enum WatchCapability {
    // Sensores fisiológicos
    HEART_RATE,
    BLOOD_OXYGEN,
    ECG,
    HRV,
    SKIN_TEMPERATURE,
    RESPIRATORY_RATE,

    // Movimento
    ACCELEROMETER,
    GYROSCOPE,
    MAGNETOMETER,
    BAROMETER,
    ALTIMETER,

    // Localização
    GPS,
    MULTIBAND_GPS,
    SONAR,

    // Atividade
    STEP_COUNTER,
    CALORIE_ESTIMATION,
    SLEEP_TRACKING,
    VO2_MAX,

    // Segurança
    FALL_DETECTION,
    SOS_BUTTON,
    WRIST_DETECTION,
    RECORD_AUDIO,
    CALL_EMERGENCY_TYPES,
    ACTIVATE_SENTINEL,

    // Interação com o operador
    SPEAKER,             // toca faixa de áudio recebida
    MICROPHONE,          // grava resposta/nota de voz
    HAPTIC_FEEDBACK,     // vibração por severidade

    // Recursos adicionais
    RAW_SENSOR_DATA,
    NOTIFICATIONS,
    REMOTE_COMMANDS;

    public static final Set<WatchCapability> ALERT_RECEIVER = EnumSet.of(NOTIFICATIONS);
}
