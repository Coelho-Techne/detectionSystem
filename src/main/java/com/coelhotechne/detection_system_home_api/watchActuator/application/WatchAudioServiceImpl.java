package com.coelhotechne.detection_system_home_api.watchActuator.application;

import com.coelhotechne.detection_system_home_api.alert.infrastructure.AlertRepository;
import com.coelhotechne.detection_system_home_api.watchActuator.api.dto.link.WatchAudioResponse;
import com.coelhotechne.detection_system_home_api.watchActuator.config.WatchLinkProperties;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.SmartWatchActuator;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.WatchAudioClip;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchAudioDirection;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchAudioFormat;
import com.coelhotechne.detection_system_home_api.watchActuator.domain.enums.WatchCapability;
import com.coelhotechne.detection_system_home_api.watchActuator.event.WatchAudioStored;
import com.coelhotechne.detection_system_home_api.watchActuator.exceptions.SmartWatchNotFoundException;
import com.coelhotechne.detection_system_home_api.watchActuator.exceptions.WatchLinkException;
import com.coelhotechne.detection_system_home_api.watchActuator.infrastructure.SmartWatchActuatorRepository;
import com.coelhotechne.detection_system_home_api.watchActuator.infrastructure.WatchAudioClipRepository;
import com.coelhotechne.detection_system_home_api.watchActuator.infrastructure.audio.WatchAudioStorage;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@Log4j2
@Service
@RequiredArgsConstructor
public class WatchAudioServiceImpl implements WatchAudioService{
    private final Clock clock;
    private final WatchAudioStorage storage;
    private final WatchLinkProperties properties;
    private final AlertRepository alertRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final WatchAudioClipRepository watchAudioClipRepository;
    private final SmartWatchActuatorRepository watchActuatorRepository;

    public record Upload(String contentType, byte[] content, Integer durationMs, UUID alertId,String label){}

    public record Content(WatchAudioClip clip,byte[] bytes){}

    @Override
    @Transactional
    public SmartWatchActuator requireWatch(UUID watchId){
        return watchActuatorRepository.findById(watchId).orElseThrow(()-> new SmartWatchNotFoundException(watchId));
    }

    @Override
    @Transactional
    public WatchAudioResponse sendToWatch(UUID watchId, Upload upload, String operator){
        SmartWatchActuator watchActuator = requireWatch(watchId);
        if (!watchActuator.isActive()){
            throw WatchLinkException.inactive(watchId);
        }
        if (!watchActuator.has(WatchCapability.SPEAKER)){
            throw WatchLinkException.missingCapability(watchId,WatchCapability.SPEAKER.name());
        }
        return store(watchActuator, WatchAudioDirection.TO_WATCH,upload,operator);
    }

    @Override
    @Transactional
    public WatchAudioResponse receiveFromWatch(UUID watchId, Upload upload) {
        SmartWatchActuator watch = requireWatch(watchId);
        if (!watch.isActive()){
            throw WatchLinkException.inactive(watchId);
        }
        if (!watch.has(WatchCapability.MICROPHONE)){
            throw WatchLinkException.missingCapability(watchId,WatchCapability.MICROPHONE.name());
        }
        return store(watch,WatchAudioDirection.FROM_WATCH,upload,watch.actorName());
    }

    @Override
    @Transactional(readOnly = true)
    public List<WatchAudioResponse> pendingForWatch(UUID watchId) {
        return watchAudioClipRepository.findByWatchIdAndDirectionAndPlayedAtIsNullAndExpiresAtAfterOrderByCreatedAtAsc(watchId,
                        WatchAudioDirection.TO_WATCH,clock.instant())
                .stream().map(WatchAudioResponse::of).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<WatchAudioResponse> list(UUID watchId, Pageable pageable) {
        requireWatch(watchId);
        return watchAudioClipRepository.findByWatchId(watchId,pageable).map(WatchAudioResponse::of);
    }

    @Override
    public Content content(UUID watchId, UUID clipId) {
        WatchAudioClip clip = watchAudioClipRepository.findByUuidAndWatchId(clipId,watchId)
                .filter(c-> c.getExpiresAt().isAfter(clock.instant()))
                .orElseThrow(()-> WatchLinkException.audioNotFound(watchId,clipId));
        byte[] bytes = storage.read(clipId).orElseThrow(()-> WatchLinkException.audioNotFound(watchId,clipId));
        return new Content(clip,bytes);
    }

    @Override
    @Transactional
    public WatchAudioResponse markPlayed(UUID watchId, UUID clipId) {
        WatchAudioClip clip = watchAudioClipRepository.findByUuidAndWatchId(clipId,watchId)
                .filter(c -> c.getDirection() == WatchAudioDirection.TO_WATCH)
                .orElseThrow(()-> WatchLinkException.audioNotFound(watchId,clipId));
        clip.markPlayed(clock.instant());
        return WatchAudioResponse.of(clip);
    }

    @Override
    @Transactional
    public int deleteAllOf(UUID watchId) {
        List<WatchAudioClip> clips = watchAudioClipRepository.findByWatchId(watchId);
        watchAudioClipRepository.deleteAll(clips);
        afterCommit(()-> clips.forEach(c-> storage.delete(c.getUuid())));
        return clips.size();
    }

    @Override
    @Transactional
    public int purgeExpired(int batchSize) {
        List<WatchAudioClip> expired = watchAudioClipRepository.findExpired(clock.instant(), PageRequest.of(0, batchSize));
        watchAudioClipRepository.deleteAll(expired);
        afterCommit(()-> expired.forEach(c-> storage.delete(c.getUuid())));
        return expired.size();
    }


    private WatchAudioResponse store(SmartWatchActuator watch,WatchAudioDirection direction,Upload upload,String createdBy){
        UUID watchId =watch.getUuid();
        byte[] content = upload.content();
        if (content == null || content.length == 0){
            throw WatchLinkException.audioRejected(watchId, HttpStatus.BAD_REQUEST,"audio body is empty");
        }
        if (content.length > properties.audioMaxBytes()){
            throw WatchLinkException.audioRejected(watchId,HttpStatus.CONTENT_TOO_LARGE, "audio is larger than "+properties.audioMaxSize());
        }
        WatchAudioFormat declared = WatchAudioFormat.ofContentType(upload.contentType()).orElseThrow(()-> WatchLinkException
                .audioRejected(watchId,HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "Content-Type "+upload.contentType()+" is not accepted; use one of: "+WatchAudioFormat.accepted()));
        WatchAudioFormat sniffed = WatchAudioFormat.sniff(content).orElseThrow(()-> WatchLinkException
                .audioRejected(watchId,HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Content is not a recognized audio file"));
        if (sniffed != declared && !(declared == WatchAudioFormat.AAC && sniffed == WatchAudioFormat.M4A)){
            throw WatchLinkException.audioRejected(watchId,HttpStatus.UNSUPPORTED_MEDIA_TYPE,"content looks like "+sniffed.getContentType()+
                    " but Content-Type says "+ declared.getContentType());
        }
        if (upload.durationMs() != null && (upload.durationMs()<=0 || upload.durationMs() > properties.audioMaxDuration().toMillis())){
            throw WatchLinkException.audioRejected(watchId,HttpStatus.BAD_REQUEST,"duration_ms must be between 1 and "+properties.audioMaxDuration().toMillis());
        }
        if (upload.alertId() != null && !alertRepository.existsById(upload.alertId())){
            throw WatchLinkException.audioRejected(watchId,HttpStatus.NOT_FOUND,"alert "+upload.alertId()+" not found");
        }

        Instant now = clock.instant();
        UUID clipId = UUID.randomUUID();
        WatchAudioClip clip = watchAudioClipRepository.save(new WatchAudioClip(
                clipId,
                watchId,
                direction,
                upload.alertId(),
                sniffed,
                content.length,
                upload.durationMs(),
                sha256(content),
                upload.label(),
                createdBy,
                now,
                now.plus(properties.audioRetention())));
        storage.store(clipId,content);
        afterRollback(()-> storage.delete(clipId));
        log.info("Audio {} {} watch {} ({} bytes, {})",clipId,direction ==
                WatchAudioDirection.TO_WATCH ? "to": "from",watchId,content.length,sniffed.getContentType());
        eventPublisher.publishEvent(new WatchAudioStored(clipId,
                watchId,
                direction,
                upload.alertId,
                sniffed.getContentType(),
                content.length,
                upload.durationMs(),
                clip.getSha256(),
                clip.getLabel(),
                createdBy,
                now));
        return WatchAudioResponse.of(clip);
    }



    private static String sha256(byte[] content){
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
        }catch (NoSuchAlgorithmException ex){
            throw new IllegalStateException(ex);
        }
    }

    private static void afterCommit(Runnable task){
        if (TransactionSynchronizationManager.isSynchronizationActive()){
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
        }else {
            task.run();
        }
    }
    private static void afterRollback(Runnable task){
        if (TransactionSynchronizationManager.isSynchronizationActive()){
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == STATUS_ROLLED_BACK) {
                        task.run();
                    }
                }
            });
        }
    }
}
