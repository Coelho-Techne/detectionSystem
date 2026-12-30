package com.coelhotechne.detection_system_home_api.watchActuator.domain.enums;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum WatchAudioFormat {
    OGG_OPUS("audio/ogg"),
    MP3("audio/mpeg"),
    AAC("audio/aac"),
    M4A("audio/mp4"),
    WAV("audio/wav"),
    AMR("audio/amr");


    private final String contentType;
    WatchAudioFormat(String contentType){
        this.contentType = contentType;
    }
    public String getContentType(){
        return contentType;
    }
    public static Optional<WatchAudioFormat>ofContentType(String contentType){
        if (contentType == null){
            return Optional.empty();
        }
        String base = contentType.split(";",2)[0].trim().toLowerCase(Locale.ROOT);
        return switch (base){
            case "audio/ogg", "audio/opus" -> Optional.of(OGG_OPUS);
            case "audio/mpeg", "audio/mp3" -> Optional.of(MP3);
            case "audio/aac", "audio/aacp" -> Optional.of(AAC);
            case "audio/mp4", "audio/m4a", "audio/x-m4a" -> Optional.of(M4A);
            case "audio/wav", "audio/wave", "audio/x-wav" -> Optional.of(WAV);
            case "audio/amr" -> Optional.of(AMR);
            default -> Optional.empty();
        };
    }

    public static Optional<WatchAudioFormat>sniff(byte[]data){
        if (data==null||data.length<12){
            return Optional.empty();
        }
        if (startsWith(data,0,"OggS")){
            return Optional.of(OGG_OPUS);
        }
        if (startsWith(data, 0, "RIFF") && startsWith(data, 8, "WAVE")) {
            return Optional.of(WAV);
        }
        if (startsWith(data, 4, "ftyp")) {
            return Optional.of(M4A);
        }
        if (startsWith(data, 0, "#!AMR")) {
            return Optional.of(AMR);
        }
        if (startsWith(data, 0, "ID3")) {
            return Optional.of(MP3);
        }
        int b0 = data[0] & 0xFF;
        int b1 = data[1] & 0xFF;
        if (b0 == 0xFF && (b1 & 0xF6)==0xF0){
            return Optional.of(AAC);
        }
        if (b0 == 0xFF && (b1 & 0xE0)==0xE0){
            return Optional.of(MP3);
        }
        return Optional.empty();
    }

    public static String accepted(){
        return String.join(", ", Arrays.stream(values()).map(WatchAudioFormat::getContentType).toList());
    }
    private static boolean startsWith(byte[] data, int offSet, String ascii){
        if (data.length<offSet+ascii.length()){
            return false;
        }
        for (int i = 0; i<ascii.length();i++){
            if (data[offSet+i]!=(byte) ascii.charAt(i)){
                return false;
            }
        }
        return true;
    }

}
