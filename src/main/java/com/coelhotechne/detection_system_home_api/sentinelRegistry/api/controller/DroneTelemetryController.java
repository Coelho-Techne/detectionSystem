package com.coelhotechne.detection_system_home_api.sentinelRegistry.api.controller;


import com.coelhotechne.detection_system_home_api.sentinelRegistry.api.dto.link.DroneFlightEventResponse;
import com.coelhotechne.detection_system_home_api.sentinelRegistry.api.dto.link.DroneLiveStateResponse;
import com.coelhotechne.detection_system_home_api.sentinelRegistry.api.dto.link.DroneStatusReportResponse;
import com.coelhotechne.detection_system_home_api.sentinelRegistry.application.DroneTelemetryQueryService;
import com.coelhotechne.detection_system_home_api.sentinelRegistry.domain.enums.DroneEventType;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

@RestController
@Tag(name = "Drone telemetry")
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/drone/{id}",produces = MediaType.APPLICATION_JSON_VALUE)
public class DroneTelemetryController {


    private final DroneTelemetryQueryService service;

    @PreAuthorize(DroneAccess.READ_AGENT)
    @GetMapping("/live")
    public ResponseEntity<DroneLiveStateResponse>live(@PathVariable UUID id){
        return ResponseEntity.ok(service.live(id));
    }
    @PreAuthorize(DroneAccess.READ_AGENT)
    @GetMapping("/reports")
    public ResponseEntity<Page<DroneStatusReportResponse>> reports(
            @PathVariable UUID id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @PageableDefault(size = 100,sort = "recordedAt",direction = Sort.Direction.DESC) Pageable pageable
            ){
        return ResponseEntity.ok(service.reports(id,from,to,pageable));
    }
    @PreAuthorize(DroneAccess.READ_AGENT)
    @GetMapping("/events")
    public ResponseEntity<Page<DroneFlightEventResponse>>events(
            @PathVariable UUID id,
            @RequestParam(name = "type",required = false) Set<DroneEventType>types,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @PageableDefault(size = 100,sort = "occurredAt",direction = Sort.Direction.DESC) Pageable pageable
    ){
        return ResponseEntity.ok(service.events(id,types,from,to,pageable));
    }
    @PreAuthorize(DroneAccess.EDIT_AGENT)
    @DeleteMapping("/coupling")
    public ResponseEntity<DroneLiveStateResponse>decouple(@PathVariable UUID id){
        return ResponseEntity.ok(service.forceDecouple(id));
    }
}
