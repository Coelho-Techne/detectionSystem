package com.coelhotechne.detection_system_home_api.serverCoupling.api.dto;

import com.coelhotechne.detection_system_home_api.serverCoupling.domain.enums.SystemNodeRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record SystemNodeRegisterRequest(
        @NotBlank @Size(max = 100) @Pattern(regexp = "^\\s*[A-Za-z0-9._-]+\\s*$")
        String nodeIdentifier,
        @NotNull
        SystemNodeRole nodeRole,
        @Size(max = 255)
        String description
) {
}
