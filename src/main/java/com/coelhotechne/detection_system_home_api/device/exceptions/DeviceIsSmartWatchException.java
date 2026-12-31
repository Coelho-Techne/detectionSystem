package com.coelhotechne.detection_system_home_api.device.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.UUID;

public class DeviceIsSmartWatchException extends ErrorResponseException {
    public DeviceIsSmartWatchException(UUID deviceId) {
        super(HttpStatus.CONFLICT,buildProblemDetail(deviceId),null);
    }

    private static ProblemDetail buildProblemDetail(UUID deviceId){
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,"Device "+deviceId+" is a smart watch; manage it through /api/v1/smartwatch");
        pd.setTitle("Operation not allowed on smart watch");
        return pd;
    }
}
