package com.coelhotechne.detection_system_home_api.serverCoupling.api.controller;

import com.coelhotechne.detection_system_home_api.serverCoupling.api.dto.SystemNodeCreatedResponse;
import com.coelhotechne.detection_system_home_api.serverCoupling.api.dto.SystemNodeRegisterRequest;
import com.coelhotechne.detection_system_home_api.serverCoupling.api.dto.SystemNodeResponse;
import com.coelhotechne.detection_system_home_api.serverCoupling.api.dto.SystemNodeUpdateRequest;
import com.coelhotechne.detection_system_home_api.serverCoupling.application.SystemNodeService;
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
import java.util.List;
import java.util.UUID;

@RestController
@Tag(name = "System node")
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/system-node",produces = MediaType.APPLICATION_JSON_VALUE)
public class SystemNodeController {

    private final SystemNodeService service;

    @PreAuthorize(SystemNodeAccess.READ_EDIT)
    @GetMapping
    public ResponseEntity<List<SystemNodeResponse>>list(){
        return ResponseEntity.ok(service.listAll());
    }
    @PreAuthorize(SystemNodeAccess.READ_EDIT)
    @GetMapping("page")
    public ResponseEntity<Page<SystemNodeResponse>>pageSystem(@PageableDefault(size = 20,sort = "nodeIdentifier")Pageable pageable){
        return ResponseEntity.ok(service.listPage(pageable));
    }
    @PreAuthorize(SystemNodeAccess.READ_EDIT)
    @GetMapping(value = "/{id}")
    public ResponseEntity<SystemNodeResponse>get(@PathVariable UUID id){
        return ResponseEntity.ok(service.getNode(id));
    }
    @PreAuthorize(SystemNodeAccess.ONLY_ADM)
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SystemNodeCreatedResponse>create(@Valid @RequestBody SystemNodeRegisterRequest request){
        SystemNodeCreatedResponse createdResponse = service.createNode(request);
        return ResponseEntity.created(URI.create("/api/v1/system-node/"+createdResponse.node().uuid()))
                .header(HttpHeaders.CACHE_CONTROL,"no-store")
                .body(createdResponse);
    }
    @PreAuthorize(SystemNodeAccess.ONLY_ADM)
    @PutMapping(value = "/{id}",consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SystemNodeResponse>update(@PathVariable UUID id, @Valid @RequestBody SystemNodeUpdateRequest request){
        return ResponseEntity.ok(service.updateNode(id,request));
    }
    @PreAuthorize(SystemNodeAccess.ONLY_ADM)
    @DeleteMapping("/{id}")
    public ResponseEntity<Void>delete(@PathVariable UUID id){
        service.deleteNode(id);
        return ResponseEntity.noContent().build();
    }
    @PreAuthorize(SystemNodeAccess.ONLY_ADM)
    @PostMapping(value = "/{id}/rotate-key")
    public ResponseEntity<SystemNodeCreatedResponse>rotateKey(@PathVariable UUID id){
        return ResponseEntity.ok().header(HttpHeaders.CACHE_CONTROL,"no-store").body(service.rotateKey(id));
    }
    @PreAuthorize(SystemNodeAccess.ONLY_ADM)
    @PostMapping("/{id}/reset-binding")
    public ResponseEntity<SystemNodeResponse>resetBinding(@PathVariable UUID id){
        return ResponseEntity.ok(service.resetMachineBinding(id));
    }
}
