package com.coelhotechne.detection_system_home_api.watchActuator.domain.enums;

public enum WatchAlertDeliveryStatus {
    QUEUED,      // gravado, o relógio ainda não confirmou o recebimento
    DELIVERED,   // o relógio recebeu (STOMP ou consulta)
    SEEN,        // o usuário abriu/viu na tela
    RESPONDED,   // o usuário respondeu pelo relógio
    CLOSED       // o alerta foi resolvido/limpo por alguém; o relógio deve tirar da tela
}
