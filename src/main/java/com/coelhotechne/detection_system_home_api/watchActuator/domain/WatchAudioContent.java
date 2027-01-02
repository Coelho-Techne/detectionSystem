package com.coelhotechne.detection_system_home_api.watchActuator.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "smart_watch_audio_content")
public class WatchAudioContent {
    private static final int MX_BYTES =  20*1024*1024;

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    @Column(name = "clip_uuid")
    private UUID clipId;

    @Lob
    @Column(name = "content", nullable = false,updatable = false,length = MX_BYTES)
    private byte[] content;

    public WatchAudioContent(UUID clipId,byte[]content){
        this.clipId = clipId;
        this.content = content;
    }
}
