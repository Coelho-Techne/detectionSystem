package com.coelhotechne.detection_system_home_api.sensor.mqtt;

import com.coelhotechne.detection_system_home_api.sensor.exceptions.SensorConcurrentModificationException;
import com.coelhotechne.detection_system_home_api.sensor.exceptions.SensorEventParseException;
import com.coelhotechne.detection_system_home_api.sensor.exceptions.SensorNotFoundException;
import com.coelhotechne.detection_system_home_api.sensor.exceptions.UnsupportedSensorEventException;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import io.micrometer.core.instrument.Timer;


import java.util.concurrent.BlockingQueue;

@Component
public class MqttIngestionMetrics {

    private final MeterRegistry registry;

    public MqttIngestionMetrics (MeterRegistry registry){
        this.registry = registry;
    }

    public  void bindQueue(BlockingQueue<?> queue){
        registry.gauge("detection.mqtt.queue.size", queue, BlockingQueue::size);
    }

    public Timer.Sample start(){
        return Timer.start(registry);
    }

    public void record(
            Timer.Sample sample,
            String topicType,
            Throwable failure
            ){
        sample.stop(registry.timer("detection.mqtt.processing","topic_type",topicType));
        registry.counter("detection.mqtt.messages","topic_type",topicType,"result",result(failure)).increment();
    }

    private String result(Throwable failure) {
        if (failure == null)return "ok";
        if (failure instanceof SensorEventParseException)return "parse_error";
        if (failure instanceof SensorNotFoundException)return "unknown_sensor";
        if (failure instanceof UnsupportedSensorEventException)return "unsupported";
        if (failure instanceof OptimisticLockingFailureException ||
                failure instanceof SensorConcurrentModificationException)return "conflict";
        return "error";
    }

    static String topicType(String topic){
        if (topic == null){
            return "unknown";
        }
        int topicIndex = topic.lastIndexOf('/');
        return topicIndex < 0 || topicIndex == topic.length()-1 ? "unknown" : topic.substring(topicIndex+1);
    }
}
