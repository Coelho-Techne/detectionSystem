package com.coelhotechne.detection_system_home_api.device.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.UUID;

public class DeviceIsDroneException extends ErrorResponseException {
    public DeviceIsDroneException(UUID deviceId) {
        super(HttpStatus.CONFLICT,buildProblemDetail(deviceId),null);
    }

    private static ProblemDetail buildProblemDetail(UUID deviceId){
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,"Device "+ deviceId +" is a drone; manage it through /api/v1/drone");
        pd.setTitle("Operation not allowed on drone");
        return pd;
    }

}
