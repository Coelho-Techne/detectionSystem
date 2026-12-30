package com.coelhotechne.detection_system_home_api.cam.exceptions.rtsp;

public class RtspException extends RuntimeException {
    private final int statusCode;

    public RtspException(int statusCode,String cause) {
        super(cause);
        this.statusCode=statusCode;
    }

    public int getStatusCode() {
        return statusCode;
    }
}
