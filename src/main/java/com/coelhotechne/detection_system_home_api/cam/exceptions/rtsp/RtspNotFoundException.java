package com.coelhotechne.detection_system_home_api.cam.exceptions.rtsp;

public class RtspNotFoundException extends RtspException {

    public RtspNotFoundException(String cause){
        super(404,cause);
    }
}
