package com.coelhotechne.detection_system.watchActuator.domain.enums;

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

    // Atividade
    STEP_COUNTER,
    CALORIE_ESTIMATION,
    SLEEP_TRACKING,
    VO2_MAX,

    // Segurança
    FALL_DETECTION,

    // Recursos adicionais
    RAW_SENSOR_DATA,
    NOTIFICATIONS,
    REMOTE_COMMANDS
}
