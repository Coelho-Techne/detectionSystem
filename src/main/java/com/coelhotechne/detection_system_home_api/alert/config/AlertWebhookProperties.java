package com.coelhotechne.detection_system_home_api.alert.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import java.net.URI;
import java.time.Duration;

@ConditionalOnProperty(prefix = "alert.webhook")
public record AlertWebhookProperties(
        URI url,
        String secret,
        Boolean allowInsecure,
        Duration timeout,
        Integer maxAttempts,
        Duration retryDelay
) {
    public AlertWebhookProperties{
        allowInsecure = allowInsecure != null && allowInsecure;
        timeout = timeout != null ? timeout: Duration.ofSeconds(5);
        maxAttempts = maxAttempts != null ? maxAttempts : 3;
        retryDelay = retryDelay != null ? retryDelay : Duration.ofSeconds(2);
        if (url != null && !url.toString().isBlank()){
            boolean https = "https".equalsIgnoreCase(url.getScheme());
            boolean http = "http".equalsIgnoreCase(url.getScheme());
            if (url.getHost() == null || !(https ||(http && allowInsecure))){
                throw new IllegalArgumentException("alert.webhook.url must be https (http only with alert.webhook.allow-insecure=true)");
            }if (secret == null || secret.length()<32){
                throw new IllegalArgumentException("alert.webhook.secret must have at least 32 characters");
            }if (maxAttempts < 1){
                throw new IllegalArgumentException("alert.webhook.max-attempts must be >= 1");
            }
        }
    }

    @Override
    public String toString(){
        return "AlertWebhookProperties[host="+(url == null ? null : url.getHost()+"]");
    }

}
