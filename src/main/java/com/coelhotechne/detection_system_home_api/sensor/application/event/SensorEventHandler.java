package com.coelhotechne.detection_system_home_api.sensor.application.event;

import com.coelhotechne.detection_system_home_api.sensor.application.auth.SensorAuthServiceImpl;
import com.coelhotechne.detection_system_home_api.sensor.domain.Sensor;
import com.coelhotechne.detection_system_home_api.sensor.event.SensorEvent;
import com.coelhotechne.detection_system_home_api.sensor.exceptions.SensorAuthenticationException;
import com.coelhotechne.detection_system_home_api.sensor.exceptions.SensorNotFoundException;
import com.coelhotechne.detection_system_home_api.sensor.infrastructure.SensorRepository;
import com.coelhotechne.detection_system_home_api.sensor.mqtt.RawSensorTopic;
import com.coelhotechne.detection_system_home_api.sensor.mqtt.SensorTopic;
import com.coelhotechne.detection_system_home_api.sensor.security.SensorPayloadSignature;
import com.coelhotechne.detection_system_home_api.sensor.security.SensorReplayGuard;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Log4j2
@Component
public class SensorEventHandler {

    private final SensorEventFactory eventFactory;
    private final SensorRepository sensorRepository;
    private final SensorEventProcessor eventProcessor;
    private final boolean requireSignature;
    private final boolean requireFreshSignature;
    private final SensorReplayGuard replayGuard;

    public SensorEventHandler(SensorEventFactory eventFactory,
                              SensorRepository sensorRepository,
                              SensorEventProcessor eventProcessor,
                              SensorReplayGuard replayGuard,
                              @Value("${sensor.mqtt.require-signature:true}") boolean requireSignature,
                              @Value("${sensor.mqtt.require-fresh-signature:false}") boolean requireFreshSignature){

        this.eventFactory = eventFactory;
        this.sensorRepository = sensorRepository;
        this.eventProcessor = eventProcessor;
        this.requireSignature = requireSignature;
        this.requireFreshSignature = requireFreshSignature;
        this.replayGuard = replayGuard;
        if (!requireSignature){
            log.warn("sensor.mqtt.require-signature=false: any MQTT client can publish as any sensor. "+
                    "Use only during the migration of legacy sensors.");
        }else if (!requireFreshSignature){
            log.info("MQTT signature v1 (no timestamp) still accepted; set sensor.mqtt.require-fresh-signature=true "
                    + "once all sensors sign with v2 to block replays.");
        }
    }

    public void handle(String rawTopic, String payload) {
        RawSensorTopic raw = RawSensorTopic.parse(rawTopic);

        Sensor sensor = sensorRepository.findByNameAndZoneName(raw.sensorName(), raw.zoneName())
                .orElseThrow(() -> new SensorNotFoundException(raw.sensorName(),
                        "Sensor '%s' not found in zone '%s'".formatted(raw.sensorName(), raw.zoneName())));

        Authenticated auth = authenticate(sensor,rawTopic,payload);
        String sensorKey = sensor.getUuid().toString();
        try {
            SensorTopic topic = new SensorTopic(sensor.getUuid(),raw.eventType());
            SensorEvent event = eventFactory.create(topic,auth.body());
            eventProcessor.process(event);
        }catch (RuntimeException e){
        if (auth.replaySignature() != null){
            replayGuard.release(sensorKey,auth.replaySignature());
        }
        throw e;
        }
        if (auth.replaySignature!=null){
            replayGuard.confirm(sensorKey,auth.replaySignature());
        }
    }

    private record Authenticated(String body, String replaySignature){
    }

    private Authenticated authenticate(Sensor sensor, String rawTopic, String payload){
        if (!SensorAuthServiceImpl.isAllowedToOperate(sensor)){
            throw new SensorAuthenticationException(sensor.getUuid().toString(),
                    "Sensor is out of operation (homologation rejected or removed); message discarded");
        }
        SensorPayloadSignature.Parsed parsed = SensorPayloadSignature.parse(payload);

        if (parsed.isSigned()){
            if (!SensorPayloadSignature.verify(sensor.getAccessKey(),rawTopic,parsed)){
                throw new SensorAuthenticationException(sensor.getUuid().toString(),
                        "Invalid MQTT payload signature");
            }

        if (parsed.isFresh()){
            SensorReplayGuard.Verdict verdict = replayGuard.check(sensor.getUuid().toString(),parsed.epochSeconds(),parsed.signatureHex());
            if (verdict!= SensorReplayGuard.Verdict.ACCEPTED){
                throw new SensorAuthenticationException(sensor.getUuid().toString(),"MQTT payload rejected: "+switch (verdict){
                    case STALE -> "timestamp outside the allowed window (clock skew or replay)";
                    case REPLAYED -> "signature already used (replay)";
                    default -> "replay protection overload";
                });
             }
            return new Authenticated(parsed.body(),parsed.signatureHex());
            } else if (requireFreshSignature){
                throw new SensorAuthenticationException(sensor.getUuid().toString(),"MQTT signature v1 rejected (sensor.mqtt.require-fresh-signature=true): use v2 with timestamp");
            }
            return new Authenticated(parsed.body(),null);
        }
        if (requireSignature){
            throw new SensorAuthenticationException(sensor.getUuid().toString(),
                    "Unsigned MQTT payload rejected (sensor.mqtt.require-signature=true)");
        }
        return new Authenticated(payload,null);
    }
}
