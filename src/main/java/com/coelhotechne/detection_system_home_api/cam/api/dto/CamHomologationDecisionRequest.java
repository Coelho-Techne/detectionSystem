package com.coelhotechne.detection_system_home_api.cam.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CamHomologationDecisionRequest(
        @NotBlank
        @Size(max = 500)
        String reason
) {
}
