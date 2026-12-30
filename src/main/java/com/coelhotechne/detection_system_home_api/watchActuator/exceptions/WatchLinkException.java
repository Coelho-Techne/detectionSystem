package com.coelhotechne.detection_system_home_api.watchActuator.exceptions;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.UUID;

public class WatchLinkException extends ErrorResponseException {
    public WatchLinkException(HttpStatus status, String title, String detail, UUID watchId) {
        super(status,buildProblemDetail(status,title,detail,watchId),null);
    }

    public static WatchLinkException inactive(UUID watchId){
        return new WatchLinkException(HttpStatus.CONFLICT,"Smart Watch Inactive","The smart watch is disabled",watchId);
    }

    public static WatchLinkException alertNotDelivered(UUID watchId, UUID alertId){
        WatchLinkException ex = new WatchLinkException(HttpStatus.NOT_FOUND,"Alert Not In Inbox","Alert "+alertId+" was not delivered to this watch",watchId);
        ex.getBody().setProperty("alertId",alertId);
        return ex;
    }

    public static WatchLinkException notAllowed(UUID watchId,String what){
        return new WatchLinkException(HttpStatus.FORBIDDEN,"Watch Action Not Allowed",what,watchId);
    }

    public static WatchLinkException missingCapability(UUID watchId, String capability){
        return new WatchLinkException(HttpStatus.UNPROCESSABLE_CONTENT,"Watch Capability Missing","The watch is not registered with capability "+capability,watchId);
    }

    public static WatchLinkException outOfWindow(UUID watchId,String field, int index,String reason){
        WatchLinkException ex = new WatchLinkException(HttpStatus.UNPROCESSABLE_CONTENT,"Watch data, rejected",field+"["+index+"]:"+reason,watchId);
        ex.getBody().setProperty("index",index);
        return ex;
    }
    public static WatchLinkException audioRejected(UUID watchId,HttpStatus status,String reason){
        return new WatchLinkException(status,"Audio Rejected",reason,watchId);
    }
    public static WatchLinkException audioNotFound(UUID watchId,UUID clipId){
        WatchLinkException ex = new WatchLinkException(HttpStatus.NOT_FOUND,"Audio Not Found","Audio clip "+clipId+" not found for this watch",watchId);
        ex.getBody().setProperty("clipId",clipId);
        return ex;
    }
    private static ProblemDetail buildProblemDetail(HttpStatus status,String title, String detail,UUID watchId){
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(status,detail);
        pd.setTitle(title);
        pd.setProperty("watchId",watchId);
        return pd;
    }


}
