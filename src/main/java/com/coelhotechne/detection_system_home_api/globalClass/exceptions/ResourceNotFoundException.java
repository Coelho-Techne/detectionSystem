package com.coelhotechne.detection_system_home_api.globalClass.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.UUID;


public class ResourceNotFoundException extends ErrorResponseException {
    public ResourceNotFoundException(String resource,UUID id) {
        super(HttpStatus.NOT_FOUND,buildProblemDetail(resource,id),null);
    }

    private static ProblemDetail buildProblemDetail(String resource, UUID id){
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND,resource+" not found");
        pd.setTitle("Not found");
        if (id!=null){
            pd.setProperty("id",id);
        }
        return pd;
    }
}
