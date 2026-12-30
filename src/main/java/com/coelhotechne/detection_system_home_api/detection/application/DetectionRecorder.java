package com.coelhotechne.detection_system_home_api.detection.application;

import com.coelhotechne.detection_system_home_api.cam.domain.base.BaseCam;
import com.coelhotechne.detection_system_home_api.cam.domain.fixed.CamFixed;
import com.coelhotechne.detection_system_home_api.cam.exceptions.CamNotFoundException;
import com.coelhotechne.detection_system_home_api.cam.infrastructure.CamRepository;
import com.coelhotechne.detection_system_home_api.detection.application.enums.DetectionOutcome;
import com.coelhotechne.detection_system_home_api.detection.domain.*;
import com.coelhotechne.detection_system_home_api.detection.domain.enums.DetectionDeviceType;
import com.coelhotechne.detection_system_home_api.detection.domain.enums.DetectionGasType;
import com.coelhotechne.detection_system_home_api.detection.domain.enums.DetectionType;
import com.coelhotechne.detection_system_home_api.detection.event.DetectionRecordedEvent;
import com.coelhotechne.detection_system_home_api.detection.infrastructure.DetectionRepository;
import com.coelhotechne.detection_system_home_api.globalClass.time.DeviceClock;
import com.coelhotechne.detection_system_home_api.sensor.domain.Sensor;
import com.coelhotechne.detection_system_home_api.sensor.domain.enums.SensorNiche;
import com.coelhotechne.detection_system_home_api.sensor.domain.payload.SensorDetectionPayload;
import com.coelhotechne.detection_system_home_api.sensor.event.SensorDetectionEvent;
import com.coelhotechne.detection_system_home_api.sensor.exceptions.SensorNotFoundException;
import com.coelhotechne.detection_system_home_api.sensor.infrastructure.SensorRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Component
public class DetectionRecorder {

    private static final Logger log = LogManager.getLogger(DetectionRecorder.class);

    static final Duration MAX_FUTURE_SKEW = Duration.ofMinutes(5);

    private final DetectionRepository repository;
    private final SensorRepository sensorRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final CamRepository camRepository;
    private final DetectionMetrics metrics;
    private final Clock clock;
    private final Duration trackDedupWindow;

    public DetectionRecorder(
            DetectionRepository repository,
            SensorRepository sensorRepository,
            CamRepository camRepository,
            ApplicationEventPublisher eventPublisher,
            DetectionMetrics detectionMetrics,
            Clock clock,
            @Value("${detection.camera.track-dedup-window:30s}")Duration trackDedupWindow) {
        this.repository = repository;
        this.sensorRepository = sensorRepository;
        this.camRepository = camRepository;
        this.eventPublisher = eventPublisher;
        this.metrics= detectionMetrics;
        this.clock = clock;
        this.trackDedupWindow= trackDedupWindow;
    }

    // ::::::::::::::::::::::::::::: SENSOR (MQTT) :::::::::::::::::::::::::::::

    @EventListener
    @Transactional(propagation = Propagation.MANDATORY)
    public  void onSensorDetection(SensorDetectionEvent event){recordedFromSensor(event);}


    DetectionRecordResult recordedFromSensor(SensorDetectionEvent event){
        SensorDetectionPayload payload = event.detection();
        if (payload == null || !payload.hasCategory()){
            log.warn("Detection payload from sensor {} - discarded",event.sensorId());
            return discard(DetectionDeviceType.SENSOR,
                    null, DetectionOutcome.INVALID,
                    "category is required");
        }
        Optional<Detection>existing = repository.findBySourceEventId(event.eventId());
        if (existing.isPresent()){
            log.debug("Detection {} from Sensor {} already recorded (redelivery) - ignored"
                    ,event.eventId(),event.sensorId());
            return duplicate(existing.get());
        }
        Sensor sensor = sensorRepository.findById(event.sensorId()).orElseThrow(()->
                new SensorNotFoundException(event.sensorId().toString()," Sensor not found!"));

        DetectionGasType gasType = resolvGas(sensor,payload);
        DetectionType type = resolveSensorType(payload.category(),gasType);

        if (type == DetectionType.UNKNOWN){
            log.info("Sensor {} (niche {}) reported unmapped detection type '{}' - recorded as UNKNOWN",
                    sensor.getUuid(), sensor.getSensorNiche(), payload.category());
        }

        if (!DetectionTypeRules.allowsSensor(sensor.getSensorNiche(),type)){
            log.warn("Sensor {} (niche {}) reported '{}' ({}), not allowed for its niche — discarded",
                    sensor.getUuid(), sensor.getSensorNiche(), payload.category(), type);
            return discard(DetectionDeviceType.SENSOR,type,DetectionOutcome.TYPE_NOT_ALLOWED,
                    "type %s not allowed for niche %s".formatted(type, sensor.getSensorNiche()));
        }
        Instant receivedAt =event.occurredAt();
        Instant detectedAt = DeviceClock.resolve(event.detectedAt(),receivedAt);

        SensorDetection detection;
        try{
            detection = new SensorDetection(
                    event.eventId(),
                    sensor,
                    type,
                    payload.category(),
                    detectedAt,
                    receivedAt,
                    payload.confidence(),
                    payload.value(),
                    payload.unit(),
                    payload.description(),
                    gasType);
        }catch (IllegalArgumentException ex){
            log.warn("Invalid detection from sensor {}: {} - discarded",
                    sensor.getUuid(), ex.getMessage());
            return discard(DetectionDeviceType.SENSOR,type,DetectionOutcome.INVALID,ex.getMessage());
        }
        return store(detection);
    }

    public DetectionRecordResult recordFromCamera(UUID camId,CamDetectionCommand command){
        if (command.eventId() == null){
            return discard(DetectionDeviceType.CAMERA,null,DetectionOutcome.INVALID,"eventId is required");
        }
        if (command.type() == null||command.type().isBlank()){
            return discard(DetectionDeviceType.CAMERA,null,DetectionOutcome.INVALID,"Type is required");
        }

        UUID sourceEventId = cameraSourceEventId(camId,command.eventId());
        Optional<Detection>existing = repository.findBySourceEventId(sourceEventId);
        if (existing.isPresent()){
            return duplicate(existing.get());
        }

        BaseCam cam = camRepository.findById(camId)
                .orElseThrow(()-> new CamNotFoundException(camId.toString()," Camera not found!"));
        DetectionType type = DetectionType.fromCode(command.type());


        if (!DetectionTypeRules.allowsCamera(type)){
            return discard(DetectionDeviceType.CAMERA,type,DetectionOutcome.TYPE_NOT_ALLOWED,
                    "Type %s not allowed for cameras".formatted(type));
        }
        if (isBelowThreshold(cam,command.confidence())){
            return discard(DetectionDeviceType.CAMERA,type,DetectionOutcome.BELOW_THRESHOLD,"confidence below camera threshold");
        }
      Instant receivedAt = clock.instant();
      Instant detectedAt = DeviceClock.resolve(command.detectedAt(),receivedAt);

      if (command.trackId()!=null && repository.existsCamTrackSince(
              camId,command.trackId(),type,detectedAt.minus(trackDedupWindow))){
          return discard(DetectionDeviceType.CAMERA,type,DetectionOutcome.TRACK_DEDUPLICATED,
                  "track %d already recorded in the last %s".formatted(command.trackId(),trackDedupWindow));
      }
      CamDetection camDetection;

      try {
          camDetection = new CamDetection(
                  sourceEventId,
                  cam,
                  type,
                  command.type(),
                  detectedAt,
                  receivedAt,
                  command.confidence(),
                  command.trackId(),
                  command.moving(),
                  command.taxon(),
                  BoundingBox.of(command.bbox()),
                  command.snapshotRef(),
                  command.modelVersion()
          );
      }catch (IllegalArgumentException ex){
          return discard(DetectionDeviceType.CAMERA,type,
                  DetectionOutcome.INVALID,ex.getMessage());
      }
      cam.recordCommunication(receivedAt);
      return store(camDetection);
    }


    static Instant resolveDetectedAt(Instant reported,Instant recivedAt){
        if (reported == null|| reported.isAfter(recivedAt.plus(MAX_FUTURE_SKEW))){
            return recivedAt;
        }
        return reported;
    }

    // ::::::::::::::::::::::::::::: COMUM :::::::::::::::::::::::::::::

    static DetectionGasType resolvGas(Sensor sensor, SensorDetectionPayload payload){
        if (sensor.getSensorNiche()!= SensorNiche.GAS){
            return null;
        }
        if (payload.gas() !=null && !payload.gas().isBlank()){
            return DetectionGasType.fromCode(payload.gas());
        }
        DetectionGasType fromCategory = DetectionGasType.fromCode(payload.category());
        return fromCategory ==DetectionGasType.UNKNOWN ? null : fromCategory;
    }
    static DetectionType resolveSensorType(String category, DetectionGasType gasType){
        return gasType!=null ? gasType.detectionType() : DetectionType.fromCode(category);
    }
    private DetectionRecordResult store(Detection detection){
        Detection saved = repository.save(detection);
        metrics.count(saved.getDeviceType(),saved.getType(),DetectionOutcome.STORED);
        if (!saved.isSourceHomologated()){
            log.debug("Detection {} recorded from non-homologated {} {}"
                    ,saved.getUuid(),
                    saved.getDeviceType(),
                    saved.getSourceEventId());
        }
        eventPublisher.publishEvent(DetectionRecordedEvent.of(saved));
        return DetectionRecordResult.stored(saved);

    }
    private DetectionRecordResult duplicate(Detection existing){
        metrics.count(existing.getDeviceType(),existing.getType(),DetectionOutcome.DUPLICATE);
        return DetectionRecordResult.duplicate(existing);
    }
    private DetectionRecordResult discard(DetectionDeviceType deviceType, DetectionType type,
                                          DetectionOutcome outcome, String reason) {
        metrics.count(deviceType, type, outcome);
        return DetectionRecordResult.discarded(outcome, reason);
    }

    private static boolean isBelowThreshold(BaseCam cam, BigDecimal confidence){
        if (confidence == null ||
                !(cam instanceof CamFixed fixed) ||
                fixed.getDetectionConfidenceThreshold() == null){
            return false;
        }
        return confidence.compareTo(BigDecimal.valueOf(fixed.getDetectionConfidenceThreshold()))<0;
    }

    static UUID cameraSourceEventId(UUID camId, UUID eventId){
        return UUID.nameUUIDFromBytes((camId + "|"+eventId).getBytes(StandardCharsets.UTF_8));
    }
}
