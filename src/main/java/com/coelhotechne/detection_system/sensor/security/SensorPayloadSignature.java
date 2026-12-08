package com.coelhotechne.detection_system.sensor.security;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;

public final class SensorPayloadSignature {
    private static final int HEX_LENGTH = 64;
    private static final String ALGORITHM  = "HmacSHA256";
    private static final String V2_PREFIX = "v2.";
    private static final int MAX_EPOCH_DIGITS = 12;

    private SensorPayloadSignature(){}
    public enum Version { NONE, V1, V2 }

    public record Parsed(Version version, String signatureHex,Long epochSeconds,String body){
        public Parsed {
            if (version == null) {
                throw new IllegalArgumentException("Version is required");
            }

            if (version == Version.V2 && epochSeconds == null) {
                throw new IllegalArgumentException("V2 requires epochSeconds");
            }

            if (version != Version.V2 && epochSeconds != null) {
                throw new IllegalArgumentException("Only V2 supports epochSeconds");
            }

            if (version == Version.NONE && signatureHex != null) {
                throw new IllegalArgumentException("Unsigned payload cannot have a signature");
            }
        }
        public Parsed(String signatureHex,String body){
            this(signatureHex == null  ? Version.NONE : Version.V1,signatureHex,null,body);
        }
        public boolean isSigned(){return signatureHex!=null;}
        public boolean isFresh(){return version == Version.V2;}

    }
    public static Parsed parse(String payload){
        if (payload == null){
            return new Parsed(null,null);
        }
        if (payload.startsWith(V2_PREFIX)){
            Parsed v2 = parseV2(payload);
            if (v2 == null){
                throw new IllegalArgumentException("Invalid V2 payload format");
            }
            return v2;
        }
        if ((payload.length() > HEX_LENGTH) && (payload.charAt(HEX_LENGTH) == '.')
                && isHex(payload,0, HEX_LENGTH)){
            return new Parsed(payload.substring(0,HEX_LENGTH),payload.substring(HEX_LENGTH+1));
        }
        return new Parsed(null, payload);
    }
    private static Parsed parseV2(String payload){
        int tsStart = V2_PREFIX.length();
        int tsEnd = payload.indexOf('.',tsStart);
        if (tsEnd <= tsStart || tsEnd - tsStart > MAX_EPOCH_DIGITS){
            return null;
        }
        for (int i = tsStart;i < tsEnd;i++){
            if (!Character.isDigit(payload.charAt(i))){
                return null;
            }
        }
        int sigStart = tsEnd + 1;
        int sigEnd = sigStart + HEX_LENGTH;
        if (payload.length() <= sigEnd || payload.charAt(sigEnd)!='.'||!isHex(payload,sigStart,sigEnd)){
            return null;
        }
        long epoch = Long.parseLong(payload.substring(tsStart,tsEnd));
        return new Parsed(Version.V2,payload.substring(sigStart,sigEnd),epoch,payload.substring(sigEnd+1));
    }

    private static boolean isHex(String s, int from, int to){
        for (int i = from; i< to;i++){
            if (Character.digit(s.charAt(i),16)<0){
                return false;
            }
        }
        return true;
    }

    public static boolean verify(String storedKeyHash, String topic, Parsed parsed){
        if(storedKeyHash == null||!parsed.isSigned()){
            return false;
        }
        byte[] expected = parsed.version() == Version.V2 ? signV2(storedKeyHash,topic,parsed.epochSeconds(),parsed.body()): sign(storedKeyHash,topic,parsed.body());
        byte[] presented = HexFormat.of().parseHex(parsed.signatureHex().toLowerCase());
        return MessageDigest.isEqual(expected,presented);
    }

    public static String signHex(String storedKeyHash, String topic, String body){
        return HexFormat.of().formatHex(sign(storedKeyHash,topic,body));
    }

    public static String signV2Payload(String storedKeyHash, String topic, long epochSeconds, String body){
        return V2_PREFIX + epochSeconds + "." + HexFormat.of().formatHex(signV2(storedKeyHash, topic, epochSeconds, body))
                + "." + body;
    }

    private static byte[] sign(String storedKeyHash, String topic, String body){
        return hmac(storedKeyHash, topic + "\n" + body);
    }
    private static byte[] signV2(String storedKeyHash, String topic, long epochSeconds, String body){
        return hmac(storedKeyHash, "v2\n" + topic + "\n" + epochSeconds + "\n" + body);
    }
    private static  byte[] hmac(String key, String message){
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(key.getBytes(StandardCharsets.UTF_8),ALGORITHM));
            return mac.doFinal(message.getBytes(StandardCharsets.UTF_8));
        }catch (GeneralSecurityException ex){
            throw new IllegalStateException("HMAC-SHA256 unavailable: ",ex);
        }
    }
}
