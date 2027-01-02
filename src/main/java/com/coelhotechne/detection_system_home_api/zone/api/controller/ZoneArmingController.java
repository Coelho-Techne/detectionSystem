package com.coelhotechne.detection_system_home_api.zone.api.controller;


import com.coelhotechne.detection_system_home_api.zone.api.dto.ZoneArmingResponse;
import com.coelhotechne.detection_system_home_api.zone.api.dto.ZoneDisarmRequest;
import com.coelhotechne.detection_system_home_api.zone.application.ZoneArmingService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@Tag(name = "Zone Arming")
@RequestMapping(value = "/api/v1/zone/{id}/arming",produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
public class ZoneArmingController {

    private final ZoneArmingService service;

    @PreAuthorize(ZoneAccess.READ)
    @GetMapping()
    public ResponseEntity<ZoneArmingResponse>current(@PathVariable UUID id){
        return ResponseEntity.ok(service.current(id));
    }

    @PreAuthorize(ZoneAccess.READ)
    @GetMapping("/history")
    public ResponseEntity<Page<ZoneArmingResponse>>history(@PathVariable UUID id,
                                                           @RequestParam(defaultValue = "0")int page,
                                                           @RequestParam(defaultValue = "50")int size){
        return ResponseEntity.ok(service.history(id, PageRequest.of(Math.max(0,page),Math.max(1,Math.min(size,200)))));
    }
    @PreAuthorize(ZoneAccess.WRITE_A_T_H)
    @PostMapping("/arm")
    public ResponseEntity<ZoneArmingResponse>arm(@PathVariable UUID id, Authentication authentication){
        return ResponseEntity.ok(service.arm(id,authentication.getName()));
    }
    @PreAuthorize(ZoneAccess.WRITE_A_T_H)
    @PostMapping("/disarm")
    public ResponseEntity<ZoneArmingResponse>disarm(@PathVariable UUID id, @Valid @RequestBody(required = false)ZoneDisarmRequest request,
                                                    Authentication authentication){
        return ResponseEntity.ok(service.disarm(id,request == null ? null : request.until(),authentication.getName()));
    }
}
