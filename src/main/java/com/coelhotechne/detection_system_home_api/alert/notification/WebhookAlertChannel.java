package com.coelhotechne.detection_system_home_api.alert.notification;

import com.coelhotechne.detection_system_home_api.alert.config.AlertWebhookProperties;
import com.coelhotechne.detection_system_home_api.alert.event.AlertChangedEvent;
import com.coelhotechne.detection_system_home_api.device.domain.Device;
import lombok.extern.log4j.Log4j2;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Clock;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;


@Log4j2
@Component
@ConditionalOnProperty("!'${alert.webhook.url}'.isBlank()")
public class WebhookAlertChannel implements AlertChannel{

    private static final int MAX_IN_FLIGHT = 200;

    private final Clock clock;
    private final HttpClient http;
    private final ObjectMapper mapper;
    private final AlertWebhookProperties properties;
    private final Semaphore inFlight = new Semaphore(MAX_IN_FLIGHT);

    public WebhookAlertChannel(AlertWebhookProperties properties,ObjectMapper mapper, Clock clock){
        this.clock = clock;
        this.mapper = mapper;
        this.properties = properties;
        this.http = HttpClient.newBuilder().connectTimeout(properties.timeout()).followRedirects(HttpClient.Redirect.NEVER).build();
    }

    @Override
    public String name() {
        return "webhook";
    }

    @Override
    public void deliver(AlertNotification notification, List<Device> recipients) {

    }
    @Override
    public void broadcast(AlertNotification notification){
        if (notification.changedEvent() == AlertChangedEvent.Change.REPEATED){
            return;
        }
        byte[] body = mapper.writeValueAsBytes(notification);
        if (!inFlight.tryAcquire()){
            log.error("Webhook: {} deliveries in flight, alert {} not sent",MAX_IN_FLIGHT,notification.alertId());
            return;
        }
        attempt(UUID.randomUUID().toString(),notification.alertId(),body,1);
    }

    private void attempt(String deliveryId, UUID alertId,byte[] body, int number){
        CompletableFuture<HttpResponse<Void>>call;
        try {
            call = http.sendAsync(request(deliveryId,body),HttpResponse.BodyHandlers.discarding());
        }catch (RuntimeException ex){
            call = CompletableFuture.failedFuture(ex);
        }
        call.whenComplete((response,error) -> {
           if (error == null && response.statusCode() / 100 == 2){
               inFlight.release();
               return;
           }
           String reason = error != null ? error.toString() : "HTTP "+response.statusCode();
           boolean retryable = error != null || response.statusCode() >= 500 || response.statusCode() == 429;
           if (retryable && number < properties.maxAttempts()){
               log.warn("Webhook: alert {} attempt {} failed ({})",alertId,number,reason);
               CompletableFuture.delayedExecutor(properties.retryDelay().toMillis() * number, TimeUnit.MILLISECONDS)
                       .execute(()-> attempt(deliveryId,alertId,body,number +1));
               return;
           }
           inFlight.release();
           log.error("Webhook: alert {} not delivered after {} attempt(s) ({})",alertId,number,reason);

        });
    }
    private HttpRequest request(String deliveryId,byte[]body){
        String timestamp = String.valueOf(clock.instant().getEpochSecond());
        return HttpRequest.newBuilder(properties.url()).timeout(properties.timeout())
                .header("Content-Type","application/json")
                .header("X-Delivery-Id",deliveryId)
                .header("X-Timestamp",timestamp)
                .header("X-Signature","sha256="+sign(timestamp,body))
                .POST(HttpRequest.BodyPublishers.ofByteArray(body)).build();
    }

    private String sign(String timestamp, byte[] body){
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(properties.secret().getBytes(StandardCharsets.UTF_8),"HmacSHA256"));
            mac.update((timestamp + ".").getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(mac.doFinal(body));
        }catch (GeneralSecurityException ex){
            throw new IllegalStateException("HMAC-SHA256 unavailable",ex);
        }
    }
}
