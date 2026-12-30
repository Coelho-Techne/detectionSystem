package com.coelhotechne.detection_system_home_api.serverCoupling.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

public class SystemNodeIdentifierConflictException extends ErrorResponseException {

    public SystemNodeIdentifierConflictException(String identifier) {
        super(HttpStatus.CONFLICT,buildProblemDetail(identifier),null);
    }

    private static ProblemDetail buildProblemDetail(String identifier){
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "node_identifier"+identifier+"is already registered");
        pd.setTitle("System Node Already Registered");
        return pd;
    }
}
