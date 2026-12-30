package com.coelhotechne.detection_system_home_api.watchActuator.domain.enums;

public enum WatchAlertResponseAction {

    ACKNOWLEDGE,  // "ciente": reconhece o alerta (TRIGGERED -> ACKNOWLEDGED)
    ON_MY_WAY,    // "a caminho": também reconhece
    CHECKING,    // "checando": reconhece que é algo desconhecido e ira verificar
    WAIT,    // "esperar": coloca o alerta em aguardo como proxima verificação
    UNKNOWN,    // "desconhecido": não reconhece irá ver os meios de resolução
    NEED_HELP,    // "preciso de ajuda": só registra e avisa os operadores
    FALSE_ALARM,  // "alarme falso": resolve com nota, se o relógio puder resolver
    RESOLVE;      // resolve (nota obrigatória para CRITICAL)

    public boolean acknowledges() {
        return this == ACKNOWLEDGE || this == ON_MY_WAY;
    }

    public boolean resolves() {
        return this == FALSE_ALARM || this == RESOLVE;
    }

    public boolean helpOperator(){return this == UNKNOWN || this == NEED_HELP;}

    public boolean checkingWait(){return this == CHECKING || this == WAIT;}
}
