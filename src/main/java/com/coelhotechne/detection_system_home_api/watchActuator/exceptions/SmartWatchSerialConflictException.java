package com.coelhotechne.detection_system_home_api.watchActuator.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

public class SmartWatchSerialConflictException extends ErrorResponseException {
    public SmartWatchSerialConflictException(String serial) {
        super(HttpStatus.CONFLICT,buildProblemDetail(serial),null);
    }

    private static ProblemDetail buildProblemDetail(String serial){
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,"A smart watch serial "+serial+ "already exists");
        pd.setTitle("Smart Watch Serial Conflict");
        return pd;
    }
}
