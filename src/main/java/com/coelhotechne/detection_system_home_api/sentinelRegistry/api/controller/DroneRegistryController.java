package com.coelhotechne.detection_system_home_api.sentinelRegistry.api.controller;

import com.coelhotechne.detection_system_home_api.sentinelRegistry.api.dto.*;
import com.coelhotechne.detection_system_home_api.sentinelRegistry.application.DroneRegistry;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.UUID;

@RestController
@Tag(name = "Drone registry")
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/drone",produces = MediaType.APPLICATION_JSON_VALUE)
public class DroneRegistryController {

    private final DroneRegistry service;

    @PreAuthorize(DroneAccess.READ_AGENT)
    @GetMapping
    public ResponseEntity<Page<DroneResponse>>list(@PageableDefault(size = 20,sort = "droneName") Pageable pageable){
        return ResponseEntity.ok(service.listPage(pageable));
    }
    @PreAuthorize(DroneAccess.READ_AGENT)
    @GetMapping("/{id}")
    public ResponseEntity<DroneResponse>get(@PathVariable UUID id){
        return ResponseEntity.ok(service.getDrone(id));
    }
    @PreAuthorize(DroneAccess.EDIT_AGENT)
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<DroneCreatedResponse>register(@Valid @RequestBody DroneRegisterRequest request){
        DroneCreatedResponse response = service.registerDrone(request);
        return ResponseEntity.created(URI.create("/api/v1/drone/"+response.droneResponse().uuid()))
                .header(HttpHeaders.CACHE_CONTROL,"no-store")
                .body(response);
    }

    @PreAuthorize(DroneAccess.EDIT_AGENT)
    @PutMapping(value = "/{id}",consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<DroneResponse>update(@PathVariable UUID id, @Valid@RequestBody DroneUpdateRequest request){
        return ResponseEntity.ok(service.updateDrone(id,request));
    }
    @PreAuthorize(DroneAccess.ONLY_ADM)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void>delete(@PathVariable UUID id){
        service.deleteDrone(id);
        return ResponseEntity.noContent().build();
    }
}
