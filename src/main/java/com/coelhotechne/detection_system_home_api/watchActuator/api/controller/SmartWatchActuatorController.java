package com.coelhotechne.detection_system_home_api.watchActuator.api.controller;

import com.coelhotechne.detection_system_home_api.watchActuator.api.dto.SmartWatchActuatorCreateRequest;
import com.coelhotechne.detection_system_home_api.watchActuator.api.dto.SmartWatchActuatorCreatedResponse;
import com.coelhotechne.detection_system_home_api.watchActuator.api.dto.SmartWatchActuatorResponse;
import com.coelhotechne.detection_system_home_api.watchActuator.api.dto.SmartWatchActuatorUpdatedRequest;
import com.coelhotechne.detection_system_home_api.watchActuator.api.dto.link.WatchAudioResponse;
import com.coelhotechne.detection_system_home_api.watchActuator.api.dto.link.WatchEventResponse;
import com.coelhotechne.detection_system_home_api.watchActuator.api.dto.link.WatchLiveStateResponse;
import com.coelhotechne.detection_system_home_api.watchActuator.application.SmartWatchRegistryService;
import com.coelhotechne.detection_system_home_api.watchActuator.application.WatchAudioService;
import com.coelhotechne.detection_system_home_api.watchActuator.application.WatchAudioServiceImpl;
import com.coelhotechne.detection_system_home_api.watchActuator.config.WatchLinkProperties;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.UUID;

@RestController
@Tag(name = "Smart watch")
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/smartwatch",produces = MediaType.APPLICATION_JSON_VALUE)
public class SmartWatchActuatorController {

    private final SmartWatchRegistryService service;
    private final WatchAudioService audioService;
    private final WatchLinkProperties properties;
    @PreAuthorize(SmartWatchActuatorAccess.READ)
    @GetMapping
    public ResponseEntity<Page<SmartWatchActuatorResponse>> list(@PageableDefault(size = 20,sort = "deviceName")Pageable pageable){
        return ResponseEntity.ok(service.list(pageable));
    }
    @PreAuthorize(SmartWatchActuatorAccess.READ)
    @GetMapping("/{id}")
    public ResponseEntity<SmartWatchActuatorResponse>get(@PathVariable UUID id){
        return ResponseEntity.ok(service.get(id));
    }

    @PreAuthorize(SmartWatchActuatorAccess.READ_EDIT)
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SmartWatchActuatorCreatedResponse>register(@Valid @RequestBody SmartWatchActuatorCreateRequest request){
        SmartWatchActuatorCreatedResponse response = service.register(request);
        return ResponseEntity.created(URI.create("/api/v1/smartwatch/"+response.watch().uuid()))
                .header(HttpHeaders.CACHE_CONTROL,"no-store")
                .body(response);
    }
    @PreAuthorize(SmartWatchActuatorAccess.READ_EDIT)
    @PutMapping(value = "/{id}",consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<SmartWatchActuatorResponse>update(@PathVariable UUID id, @Valid @RequestBody SmartWatchActuatorUpdatedRequest request){
        return ResponseEntity.ok(service.update(id,request));
    }
    @PreAuthorize(SmartWatchActuatorAccess.ONLY_ADM)
    @DeleteMapping(value = "/{id}")
    public ResponseEntity<Void>delete(@PathVariable UUID id){
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    @PreAuthorize(SmartWatchActuatorAccess.READ)
    @GetMapping("/{id}/live")
    public ResponseEntity<WatchLiveStateResponse>liveState(@PathVariable UUID id){
        return ResponseEntity.ok(service.liveState(id));
    }
    @PreAuthorize(SmartWatchActuatorAccess.READ)
    @GetMapping("/{id}/events")
    public ResponseEntity<Page<WatchEventResponse>>events(@PathVariable UUID id,@PageableDefault(size = 50, sort = "occurredAt",direction = Sort.Direction.DESC) Pageable pageable){
        return ResponseEntity.ok(service.events(id,pageable));
    }
    @PreAuthorize(SmartWatchActuatorAccess.SEND_AUDIO)
    @PostMapping(value = "/{id}/audio",consumes = MediaType.ALL_VALUE)
    public ResponseEntity<WatchAudioResponse>sendAudio(@PathVariable UUID id,
                                                       @RequestParam(name = "alert_id",required = false)UUID alertId,
                                                       @RequestParam(name = "label",required = false)String label,
                                                       @RequestParam(name = "duration_ms",required = false)Integer durationMs,
                                                       HttpServletRequest request,
                                                       Authentication authentication){
        byte[] content = AudioBody.read(request,properties.audioMaxBytes());
        WatchAudioResponse response = audioService.sendToWatch(id,
                new WatchAudioServiceImpl.Upload(request.getContentType(),content,durationMs,alertId,label),authentication.getName());
        return ResponseEntity.created(URI.create("/api/v1/smartwatch/"+id+"/audio/"+response.clipId()+"/content"))
                .body(response);
    }
    @PreAuthorize(SmartWatchActuatorAccess.READ)
    @GetMapping("/{id}/audio")
    public ResponseEntity<Page<WatchAudioResponse>>listAudio(@PathVariable UUID id,
                                                             @PageableDefault(size = 50,sort = "createdAt",direction = Sort.Direction.DESC)
                                                             Pageable pageable){
        return ResponseEntity.ok(audioService.list(id,pageable));
    }
    @PreAuthorize(SmartWatchActuatorAccess.SEND_AUDIO)
    @GetMapping(value = "/{id}/audio/{clipId}/content",produces = MediaType.ALL_VALUE)
    public ResponseEntity<byte[]>audioContent(@PathVariable UUID id,@PathVariable UUID clipId){
        WatchAudioServiceImpl.Content content = audioService.content(id,clipId);
        return AudioBody.respond(content.clip(),content.bytes());
    }
}
