package com.coelhotechne.detection_system_home_api.cam.exceptions.rtsp;

public class RtspSessionNotFoundException extends RtspException{
    public RtspSessionNotFoundException(String cause) {
        super(504,cause);
    }
}
