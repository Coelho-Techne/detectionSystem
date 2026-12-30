package com.coelhotechne.detection_system_home_api.watchActuator.infrastructure.audio;

import lombok.extern.log4j.Log4j2;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.Optional;
import java.util.UUID;

@Log4j2
public class FileSystemWatchAudioStorage implements WatchAudioStorage{

    private final Path root;

    public FileSystemWatchAudioStorage(Path root){
        this.root = root.toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.root);
        }catch (IOException e){
            throw new UncheckedIOException("Cannot create watch audio dir "+this.root,e);
        }
        log.info("Watch audio storage at {}",this.root);
    }

    @Override
    public void store(UUID clipId, byte[] content) {
        Path target = pathOf(clipId);
        try {
            Files.createDirectories(target.getParent());
            Path tmp = target.resolveSibling(clipId+".tmp");
            Files.write(tmp,content, StandardOpenOption.CREATE,StandardOpenOption.TRUNCATE_EXISTING,StandardOpenOption.WRITE);
            Files.move(tmp,target, StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);
        }catch (IOException ex){
            throw new UncheckedIOException("Cannot store audio clip "+clipId,ex);
        }
    }

    @Override
    public Optional<byte[]> read(UUID clipId) {
        Path path = pathOf(clipId);
        if (!Files.isRegularFile(path)){
            return Optional.empty();
        }
        try {
            return Optional.of(Files.readAllBytes(path));
        }catch (IOException ex){
            throw new UncheckedIOException("Cannot read audio clip "+clipId,ex);
        }
    }

    @Override
    public void delete(UUID clipId) {
        try {
            Files.deleteIfExists(pathOf(clipId));
        }catch (IOException ex){
            log.warn("Cannot delete audio clip {}: {}",clipId,ex.getMessage());
        }
    }


    private Path pathOf(UUID clipId){
        String id = clipId.toString();
        return root.resolve(id.substring(0,2)).resolve(id+".bin");
    }
}
