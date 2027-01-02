package com.coelhotechne.detection_system_home_api.sensor.mqtt;

import com.coelhotechne.detection_system_home_api.cluster.bus.ClusterBusListener;
import com.coelhotechne.detection_system_home_api.cluster.config.ClusterProperties;
import com.coelhotechne.detection_system_home_api.sensor.exceptions.SensorAuthenticationException;
import jakarta.annotation.PreDestroy;

import com.coelhotechne.detection_system_home_api.sensor.application.event.SensorEventHandler;
import io.micrometer.core.instrument.Timer;
import lombok.extern.log4j.Log4j2;
import org.eclipse.paho.client.mqttv3.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.RecoverableDataAccessException;
import org.springframework.dao.TransientDataAccessException;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;
import org.springframework.transaction.CannotCreateTransactionException;

import java.net.ConnectException;
import java.nio.charset.StandardCharsets;
import java.sql.SQLRecoverableException;
import java.sql.SQLTransientException;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;


@Service
@Log4j2
public class MqttSensorClient implements MqttCallbackExtended{
    private static final int COMMAND_QOS = 1 ;
    private static final long MAX_RETRY_BACKOFF_MILLIS = 30_000;
    private static final String[] EVENT_TOPICS = {
            "home/+/+/detection",
            "home/+/+/status",
            "home/+/+/telemetry",
            "home/+/+/selftest"
    }; // status | telemetry | detection

    private final MqttClient client;
    private final MqttConnectOptions options;
    private final SensorEventHandler eventHandler;
    private final TaskScheduler scheduler;
    private final MqttIngestionMetrics metrics;
    private final MqttDeadLetterStore deadLetterStore;
    private final ThreadPoolExecutor ingestion;
    private final boolean enabled;
    private final Duration retryDelay;
    private final Duration transientRetryWindow;
    private final ClusterProperties cluster;
    private final ObjectProvider<ClusterBusListener> clusterListener;
    private final String[] subscriptionFilters;
    private final int[] subscriptionQos;

    private volatile boolean subscriptionHealthy;
    private volatile long lastMessageAtMillis;
    private volatile boolean stopping;

    public MqttSensorClient (
        MqttClient client,
        MqttConnectOptions options,
        SensorEventHandler eventHandler,
        TaskScheduler scheduler,
        MqttIngestionMetrics metrics,
        SensorMqttProperties properties,
        ClusterProperties cluster,
        ObjectProvider<ClusterBusListener>clusterListener,
        MqttDeadLetterStore deadLetter
    ){
        this.client = client;
        this.options = options;
        this.eventHandler = eventHandler;
        this.scheduler = scheduler;
        this.metrics = metrics;
        this.deadLetterStore = deadLetter;
        this.enabled = properties.enabled();
        this.retryDelay=properties.reconnectDelay();
        this.cluster =cluster;
        this.clusterListener = clusterListener;
        this.transientRetryWindow = properties.transientRetryWindow();
        this.subscriptionFilters = subscriptionFilters(cluster);
        this.subscriptionQos = new int[subscriptionFilters.length];
        Arrays.fill(this.subscriptionQos,1);
        if (Boolean.TRUE.equals(properties.cleanSession())){
            log.warn("sensor.mqtt.clean-session=true: the broker drops queued sensor messages while this API is down");
        }
        AtomicInteger counter = new AtomicInteger();
        this.ingestion = new ThreadPoolExecutor(
                properties.ingestionThreads(),
                properties.ingestionThreads(),
                0L,
                TimeUnit.MILLISECONDS,
                new ArrayBlockingQueue<>(properties.ingestionQueueCapacity()),
                r -> {
                    Thread t = new Thread(r,"mqtt-ingest"+counter.incrementAndGet());
                    t.setDaemon(true);
                    return  t;
                },
                new ThreadPoolExecutor.CallerRunsPolicy());
            metrics.bindQueue(ingestion.getQueue());
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start(){
        client.setCallback(this);
        client.setManualAcks(true);
        if (!enabled){
            log.warn("MQTT disabled (sensor.mqtt.enabled=false): no sensor events will be received");
            return;
        }
        tryConnection();
    }
    @PreDestroy
    public  void stop() throws InterruptedException{
        stopping =true;
        ingestion.shutdown();
        if (!ingestion.awaitTermination(10,TimeUnit.SECONDS)){
            log.warn("MQTT ingestion pool did not drain in 10s; {} message(s) left unacknowledged "+"(the broker redelivers them on the next start)",ingestion.getQueue().size());
            ingestion.shutdownNow();
        }
        try {
            if (client.isConnected()){
                client.disconnect(5_000);
            }
        }catch (MqttException ex){
            log.warn("MQTT disconnect failed: ",ex);
        }
        try {
            client.close();
        }catch (MqttException ex){
            log.debug("MQTT client close failed",ex);
        }
    }

    private void tryConnection() {
        if (stopping){
            return;
        }
    try {
        client.connect(options);
    }catch (MqttException ex){
        log.warn("MQTT broker unavailable ({}) retrying in {}s",ex.getMessage(),retryDelay.toSeconds());
        scheduler.schedule(this::tryConnection, Instant.now().plus(retryDelay));
        }
    }
    private void subscribe(){
        if (stopping){
            return;
        }
        try {
            client.subscribe(subscriptionFilters,subscriptionQos);
            subscriptionHealthy = true;
            log.info("Subscribed to {}",String.join(", ",subscriptionFilters));
        }catch (MqttException ex){
            subscriptionHealthy = false;
            log.error("Failed to subscribe; retrying in {}s; error: {}",retryDelay.toSeconds(),ex);
            scheduler.schedule(this::subscribe,Instant.now().plus(retryDelay));
        }
    }
    // :::::::::::::::::::::::::: MQTT Extend Patch ::::::::::::::::::::::::::
    @Override
    public void connectComplete(boolean reconnect, String serverUri) {
    log.info("MQTT {} to {}",reconnect ? "reconnected" : "connected",serverUri);
    scheduler.schedule(this::subscribe,Instant.now());
    }

    @Override
    public void connectionLost(Throwable throwable) {
        subscriptionHealthy = false;
    log.warn("MQTT connection lost; automatic reconnect in progress",throwable);
    }

    @Override
    public void messageArrived(String topic, MqttMessage mqttMessage) throws Exception {
        if(stopping){
            return;
        }
        int id = mqttMessage.getId();
        int qos = mqttMessage.getQos();
        if (cluster.isEnabled() && cluster.busTopic().equals(topic)){
            byte[] raw = mqttMessage.getPayload();
            ClusterBusListener listener = clusterListener.getIfAvailable();
            ack(id,qos);
            if (listener!=null){
                ingestion.execute(()->{
                    try {
                        listener.onMessage(raw);
                    }catch (RuntimeException ex){
                        log.warn("Cluster bus message failed",ex);
                    }
                });
            }
            return;
        }
        lastMessageAtMillis = System.currentTimeMillis();
        byte[] raw = mqttMessage.getPayload();
        ingestion.execute(()-> process(topic,raw,id,qos));
    }

    void process(String topic, byte[] raw, int id, int qos){
        String payload = new String(raw,StandardCharsets.UTF_8);
        Timer.Sample sample = metrics.start();
        Throwable failure = null;
        long deadline = System.currentTimeMillis() + transientRetryWindow.toMillis();
        long backoff = 500;
        try {
            while (true){
                try {
                    eventHandler.handle(topic,payload);
                    failure = null;
                    ack(id,qos);
                    return;
                }catch (RuntimeException ex){
                    failure = ex;
                    if (!isTransient(ex)){
                    if (ex instanceof SensorAuthenticationException){
                        log.warn("MQTT message on {} rejected :{}", topic,ex.getMessage());
                    }else {
                        log.error("Failed to process message on {}",topic,ex);
                        deadLetterStore.store(topic,raw,ex.getClass().getSimpleName()+": "+ex.getMessage());
                    }
                    ack(id,qos);
                    return;
                    }
                    if (stopping){
                        log.warn("MQTT message on {} not processed before shutdown; left unacknowledged",topic);
                        return;
                    }
                    if (System.currentTimeMillis() + backoff > deadline){
                        deadLetterStore.store(topic,raw,"transient failure for more than "+transientRetryWindow+": "+ex.getMessage());
                        ack(id,qos);
                        return;
                    }
                    log.warn("Transient failure processing {} ({}); retrying in {} ms",topic,ex.getMessage(),backoff);
                    try {
                        Thread.sleep(backoff);
                    }catch (InterruptedException exc){
                        Thread.currentThread().interrupt();
                        return;
                    }
                    backoff = Math.min(backoff*2,MAX_RETRY_BACKOFF_MILLIS);
                }
            }
        }finally {
            metrics.record(sample,MqttIngestionMetrics.topicType(topic),failure);
        }
    }
    private void ack(int id, int qos){
        if (qos == 0){
            return;
        }
        try {
            client.messageArrivedComplete(id,qos);
        }catch (MqttException | RuntimeException ex){
            log.debug("MQTT ack of message {} failed ({}); it will be redelivered",id,ex.getMessage());
        }
    }
    public static boolean isTransient(Throwable ex){
        for (Throwable t = ex; t!=null;t=t.getCause()){
            if (t instanceof TransientDataAccessException
                    || t instanceof RecoverableDataAccessException
                    || t instanceof DataAccessResourceFailureException
                    || t instanceof CannotCreateTransactionException
                    || t instanceof SQLTransientException
                    || t instanceof SQLRecoverableException
                    || t instanceof ConnectException){
                return true;
            }
            if (t.getCause() == t){
                break;
            }
        }
        return false;
    }
    @Override
    public void deliveryComplete(IMqttDeliveryToken iMqttDeliveryToken) {
        // :::::::::::::::::::::::::: Nothing ::::::::::::::::::::::::::
    }
    public boolean isConnected(){
        return client.isConnected();
    }

    public void publish(String topic, byte[] payload, int qos)throws MqttException{
        MqttMessage message = new MqttMessage(payload);
        message.setQos(qos);
        message.setRetained(false);
        client.publish(topic,message);
    }
    public void publishCommand(String topic, String command)throws MqttException{
        publish(topic,command.getBytes(StandardCharsets.UTF_8),COMMAND_QOS);
    }
    static String[] subscriptionFilters(ClusterProperties cluster){
        if (!cluster.isEnabled()){
            return EVENT_TOPICS.clone();
        }
        String[] filters = new String[EVENT_TOPICS.length+1];
        for (int i = 0; i< EVENT_TOPICS.length;i++){
            filters[i] = "$share/"+cluster.mqttShareGroup() + "/" + EVENT_TOPICS[i];
        }
        filters[EVENT_TOPICS.length] = cluster.busTopic();
        return filters;
    }
    public boolean isSubscriptionHealthy(){
        return subscriptionHealthy;
    }

    public long secondsSinceLastMessage(){
        return lastMessageAtMillis  == 0 ? -1 :(System.currentTimeMillis() - lastMessageAtMillis)/1000;
    }
}

