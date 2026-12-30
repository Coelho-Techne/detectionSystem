package com.coelhotechne.detection_system_home_api.watchActuator.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.UUID;

public class SmartWatchNotFoundException extends ErrorResponseException {
    public SmartWatchNotFoundException(UUID watchId) {
        super(HttpStatus.NOT_FOUND,buildProblemDetail(watchId),null);
    }

    private static ProblemDetail buildProblemDetail(UUID watchId){
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND,"Smart watch"+ watchId+" not found");
        pd.setTitle("Smart Watch Not Found");
        return pd;
    }
}
