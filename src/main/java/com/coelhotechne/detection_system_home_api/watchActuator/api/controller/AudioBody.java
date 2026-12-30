package com.coelhotechne.detection_system_home_api.watchActuator.api.controller;

import com.coelhotechne.detection_system_home_api.watchActuator.domain.WatchAudioClip;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.*;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.io.InputStream;
import java.time.Duration;

final class AudioBody {

    private AudioBody(){}

    static byte[] read(HttpServletRequest request, long maxBytes){
        long declared = request.getContentLengthLong();
        if (declared > maxBytes){
            throw new ResponseStatusException(HttpStatus.CONTENT_TOO_LARGE,"audio is larger than "+ maxBytes+" bytes");
        }
        try (InputStream in = request.getInputStream()){
            return in.readNBytes((int) Math.min(Integer.MAX_VALUE - 8, maxBytes + 1 ));
        }catch (IOException ex){
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"cannot read audio body");
        }
    }

    static ResponseEntity<byte[]> respond(WatchAudioClip clip,byte[] bytes){
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(clip.getFormat().getContentType()))
                .contentLength(bytes.length)
                .eTag("\""+clip.getSha256()+"\"")
                .header("X-Audio-Sha256", clip.getSha256())
                .cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate())
                .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.inline()
                        .filename(clip.getUuid() + extension(clip)).build().toString())
                .body(bytes);
    }

    private static String extension(WatchAudioClip clip){
        return switch (clip.getFormat()){
            case OGG_OPUS -> ".ogg";
            case MP3 -> ".mp3";
            case AAC -> ".aac";
            case M4A -> ".m4a";
            case WAV -> ".wav";
            case AMR -> ".amr";
        };
    }
}
