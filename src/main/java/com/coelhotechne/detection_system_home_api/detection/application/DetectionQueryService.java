package com.coelhotechne.detection_system_home_api.detection.application;

import com.coelhotechne.detection_system_home_api.detection.api.dto.DetectionDetailResponse;
import com.coelhotechne.detection_system_home_api.detection.api.dto.DetectionResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

public interface DetectionQueryService {
    Page<DetectionResponse> search(DetectionFilter filter, Pageable pageable);

    /** @throws com.coelhotechne.detection_system_home_api.detection.exceptions.DetectionNotFoundException */
    DetectionDetailResponse get(UUID id);
}
