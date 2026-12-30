package com.coelhotechne.detection_system_home_api.cam.domain.connectioncam;

import com.coelhotechne.detection_system_home_api.cam.domain.homologation.CamConnectionTestOutcome;

public interface CamConnectionTestProbe {
    CamConnectionTestOutcome test(CamConnectionProfile connection);
}
