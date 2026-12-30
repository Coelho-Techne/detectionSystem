package com.coelhotechne.detection_system_home_api.watchActuator.api.controller;


import com.coelhotechne.detection_system_home_api.security.config.device.DeviceAuthenticationToken;
import com.coelhotechne.detection_system_home_api.watchActuator.api.dto.SmartWatchActuatorResponse;
import com.coelhotechne.detection_system_home_api.watchActuator.api.dto.link.*;
import com.coelhotechne.detection_system_home_api.watchActuator.application.*;
import com.coelhotechne.detection_system_home_api.watchActuator.config.WatchLinkProperties;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@Tag(name = "Smart watch link (watch API)")
@RequiredArgsConstructor
@PreAuthorize(SmartWatchActuatorAccess.WATCH)
@RequestMapping(value = "/api/v1/watch-link",produces = MediaType.APPLICATION_JSON_VALUE)
public class WatchLinkController {

    private final WatchLinkService watchLinkService;
    private final WatchAudioService watchAudioService;
    private final SmartWatchRegistryService registry;
    private final WatchLinkProperties properties;

    @GetMapping("/me")
    public ResponseEntity<SmartWatchActuatorResponse>me(Authentication auth){
        return ResponseEntity.ok(registry.get(watchId(auth)));
    }

    @PostMapping(value = "/heartbeat",consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<WatchHeartbeatResponse>heartbeat(Authentication authentication,
                                                           @Valid @RequestBody WatchHeartbeatRequest request){
        return ResponseEntity.ok(watchLinkService.heartbeat(watchId(authentication),request));
    }
    @PostMapping(value = "/events",consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<WatchIngestResponse>events(Authentication authentication, @Valid @RequestBody WatchEventBatchRequest request){
        return ResponseEntity.ok(watchLinkService.ingestEvents(watchId(authentication),request));
    }
    @GetMapping("/alerts")
    public ResponseEntity<List<WatchInboxItem>> inbox(Authentication authentication,
                                                      @RequestParam(name = "pending",defaultValue = "true")
                                                      boolean pending){
        return ResponseEntity.ok(watchLinkService.inbox(watchId(authentication),pending));
    }
    @PostMapping(value = "/alerts/{alertId}/receipt")
    public ResponseEntity<Void>receipt(Authentication authentication,@PathVariable UUID alertId,
                                       @Valid @RequestBody WatchAlertReceiptRequest request){
        watchLinkService.receipt(watchId(authentication),alertId,request.receipt());
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/alerts/{alertId}/response",consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<WatchAlertResponseResult>respond(Authentication authentication,@PathVariable UUID alertId,
                                                           @Valid @RequestBody
                                                           WatchAlertResponseRequest request){
        return ResponseEntity.ok(watchLinkService.respond(watchId(authentication),alertId,request));
    }

    @PostMapping(value = "/audio",consumes = MediaType.ALL_VALUE)
    public ResponseEntity<WatchAudioResponse>uploadAudio(Authentication authentication,
                                                         @RequestParam(name = "alert_id",required = false)
                                                         UUID alertId,
                                                         @RequestParam(name = "duration_ms",required = false)
                                                         Integer durationMs,
                                                         HttpServletRequest request){
        UUID watchId = watchId(authentication);
        byte[] content = AudioBody.read(request,properties.audioMaxBytes());
        WatchAudioResponse response = watchAudioService.receiveFromWatch(watchId,
                new WatchAudioServiceImpl.Upload(request.getContentType(),content,durationMs,alertId,null));
        return ResponseEntity.created(URI.create("/api/v1/watch-link/audio/"+response.clipId()+"/content")).body(response);
    }
    @GetMapping("/audio")
    public ResponseEntity<List<WatchAudioResponse>>pendingAudio(Authentication authentication){
        return ResponseEntity.ok(watchAudioService.pendingForWatch(watchId(authentication)));
    }
    @GetMapping(value = "/audio/{clipId}/content",produces = MediaType.ALL_VALUE)
    public ResponseEntity<byte[]>audioContent(Authentication authentication,@PathVariable UUID clipId){
        WatchAudioServiceImpl.Content content = watchAudioService.content(watchId(authentication),clipId);
        return AudioBody.respond(content.clip(),content.bytes());
    }
    @PostMapping("/audio/{clipId}/played")
    public ResponseEntity<WatchAudioResponse>played(Authentication authentication,@PathVariable UUID clipId){
        return ResponseEntity.ok(watchAudioService.markPlayed(watchId(authentication),clipId));
    }
    private static UUID watchId(Authentication authentication){
        return ((DeviceAuthenticationToken) authentication).getDeviceId();
    }

}
