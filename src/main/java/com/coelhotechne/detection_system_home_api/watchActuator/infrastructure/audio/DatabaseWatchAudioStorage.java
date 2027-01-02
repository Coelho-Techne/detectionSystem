package com.coelhotechne.detection_system_home_api.watchActuator.infrastructure.audio;

import com.coelhotechne.detection_system_home_api.watchActuator.domain.WatchAudioContent;
import com.coelhotechne.detection_system_home_api.watchActuator.infrastructure.WatchAudioContentRepository;
import lombok.extern.log4j.Log4j2;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.Optional;
import java.util.UUID;

@Log4j2
public class DatabaseWatchAudioStorage implements WatchAudioStorage {
    private final WatchAudioContentRepository repository;
    private final TransactionTemplate template;
    public DatabaseWatchAudioStorage(WatchAudioContentRepository contentRepository,
                                     PlatformTransactionManager transactionManager) {
        this.repository = contentRepository;
        this.template = new TransactionTemplate(transactionManager);
        this.template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    public void store(UUID clipId, byte[] content) {
        repository.save(new WatchAudioContent(clipId,content));
    }

    @Override
    public Optional<byte[]> read(UUID clipId) {
        return repository.findById(clipId).map(WatchAudioContent::getContent);
    }

    @Override
    public void delete(UUID clipId) {
        try {
            template.executeWithoutResult(s -> repository.deleteContent(clipId));
        }catch (RuntimeException e){
            log.warn("Cannot delete audio clip {}: {}",clipId,e.getMessage());
        }
    }
}
