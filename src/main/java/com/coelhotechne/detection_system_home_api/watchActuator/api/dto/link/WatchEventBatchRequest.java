package com.coelhotechne.detection_system_home_api.watchActuator.api.dto.link;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.annotation.JsonNaming;

import java.util.List;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record WatchEventBatchRequest(
        @NotEmpty @Size(max = 200)
        List<@Valid WatchEventItem>events
) {
}
