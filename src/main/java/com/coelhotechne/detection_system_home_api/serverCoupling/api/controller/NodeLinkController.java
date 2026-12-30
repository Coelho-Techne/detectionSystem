package com.coelhotechne.detection_system_home_api.serverCoupling.api.controller;

import com.coelhotechne.detection_system_home_api.serverCoupling.api.dto.NodeHeartbeatRequest;
import com.coelhotechne.detection_system_home_api.serverCoupling.api.dto.NodeHeartbeatResponse;
import com.coelhotechne.detection_system_home_api.serverCoupling.api.dto.SystemNodeResponse;
import com.coelhotechne.detection_system_home_api.serverCoupling.application.NodeLinkService;
import com.coelhotechne.detection_system_home_api.serverCoupling.application.SystemNodePrincipal;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@Tag(name = "Node link")
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/node-link",produces = MediaType.APPLICATION_JSON_VALUE)
public class NodeLinkController {

    private final NodeLinkService service;

    @PreAuthorize(SystemNodeAccess.NODE)
    @PostMapping(value = "/heartbeat",consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<NodeHeartbeatResponse>heartbeat(
            @AuthenticationPrincipal SystemNodePrincipal node,
            @Valid @RequestBody NodeHeartbeatRequest request,
            HttpServletRequest http
            ){
        return ResponseEntity.ok(service.heartbeat(node,request,http.getRemoteAddr()));
    }

    @PreAuthorize(SystemNodeAccess.NODE)
    @GetMapping("/me")
    public ResponseEntity<SystemNodeResponse>me(@AuthenticationPrincipal SystemNodePrincipal node){
        return ResponseEntity.ok(service.me(node));
    }

}
