package com.coelhotechne.detection_system_home_api.serverCoupling.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.UUID;

public class SystemNodeNotFoundException extends ErrorResponseException {
    public SystemNodeNotFoundException(UUID nodeId) {
        super(HttpStatus.NOT_FOUND,buildProblemDetail(nodeId),null);
    }

    private static ProblemDetail buildProblemDetail(UUID nodeId){
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND,"System node: "+nodeId+" not found");
        pd.setTitle("System Node Not Found");
        pd.setProperty("nodeId",nodeId);
        return pd;
    }

}


