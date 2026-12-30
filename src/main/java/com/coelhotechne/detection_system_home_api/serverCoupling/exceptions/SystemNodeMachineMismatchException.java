package com.coelhotechne.detection_system_home_api.serverCoupling.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.UUID;

public class SystemNodeMachineMismatchException extends ErrorResponseException {
    public SystemNodeMachineMismatchException(UUID nodeId) {
        super(HttpStatus.CONFLICT,buildProblemDetail(nodeId),null);
    }

    private static ProblemDetail buildProblemDetail(UUID nodeId){
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
                "machine_id does not mach the machine bound to this node; an ADMIN must reset the binding");
        pd.setTitle("Machine Mismatch");
        pd.setProperty("nodeId",nodeId);
        return pd;
    }
}
