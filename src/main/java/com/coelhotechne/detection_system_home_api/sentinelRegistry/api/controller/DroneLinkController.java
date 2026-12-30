package com.coelhotechne.detection_system_home_api.sentinelRegistry.api.controller;


import com.coelhotechne.detection_system_home_api.sentinelRegistry.api.dto.link.*;
import com.coelhotechne.detection_system_home_api.sentinelRegistry.application.DroneLinkService;
import com.coelhotechne.detection_system_home_api.serverCoupling.application.SystemNodePrincipal;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@Tag(name = "Drone link (controller API)")
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/node-link/drones",produces = MediaType.APPLICATION_JSON_VALUE)
public class DroneLinkController {


    private final DroneLinkService service;

    @GetMapping
    @PreAuthorize(DroneAccess.CONTROLLER)
    public ResponseEntity<List<CoupledDroneResponse>>myDrones(@AuthenticationPrincipal SystemNodePrincipal controller){
        return ResponseEntity.ok(service.myDrones(controller));
    }
    @PreAuthorize(DroneAccess.CONTROLLER)
    @GetMapping("/{id}")
    public ResponseEntity<CoupledDroneResponse>myDrone(@AuthenticationPrincipal SystemNodePrincipal controller,
                                                       @PathVariable UUID id){
        return ResponseEntity.ok(service.myDrone(controller,id));
    }

    @PreAuthorize(DroneAccess.CONTROLLER)
    @PostMapping(value = "/{id}/coupling",consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CoupledDroneResponse>couple(@AuthenticationPrincipal SystemNodePrincipal controller,
                                                      @PathVariable UUID id,
                                                      @Valid @RequestBody DroneCouplingRequest request){
        return ResponseEntity.ok(service.couple(controller,id,request.accessKey()));
    }
    @PreAuthorize(DroneAccess.CONTROLLER)
    @DeleteMapping("/{id}/coupling")
    public ResponseEntity<Void>decouple(@AuthenticationPrincipal SystemNodePrincipal controller,
                                        @PathVariable UUID id){
        service.decouple(controller,id);
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize(DroneAccess.CONTROLLER)
    @PostMapping(value = "/{id}/reports")
    public ResponseEntity<DroneIngestResponse>reports(
            @AuthenticationPrincipal SystemNodePrincipal controller,
            @PathVariable UUID id,
            @Valid @RequestBody DroneStatusBatchRequest request
            ){
        return ResponseEntity.ok(service.ingestReports(controller,id,request));
    }
    @PreAuthorize(DroneAccess.CONTROLLER)
    @PostMapping(value = "/{id}/events")
    public ResponseEntity<DroneIngestResponse>events(
            @AuthenticationPrincipal SystemNodePrincipal controller,
            @PathVariable UUID id,
            @Valid @RequestBody DroneEventBatchRequest request
    ){
        return ResponseEntity.ok(service.ingestEvents(controller,id,request));
    }
}
