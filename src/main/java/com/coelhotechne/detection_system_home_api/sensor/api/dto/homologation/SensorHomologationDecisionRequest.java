package com.coelhotechne.detection_system_home_api.sensor.api.dto.homologation;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SensorHomologationDecisionRequest (
        @NotBlank
        @Size(max = 500)
        String reason
){
}
