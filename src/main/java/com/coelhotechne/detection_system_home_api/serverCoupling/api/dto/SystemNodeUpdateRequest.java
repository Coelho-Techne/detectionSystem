package com.coelhotechne.detection_system_home_api.serverCoupling.api.dto;

import com.coelhotechne.detection_system_home_api.serverCoupling.domain.enums.SystemNodeRole;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;


@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record SystemNodeUpdateRequest(
        @NotNull
        SystemNodeRole nodeRole,
        @Size(max = 255)
        String description,
        @NotNull
        Boolean enabled
){
}
