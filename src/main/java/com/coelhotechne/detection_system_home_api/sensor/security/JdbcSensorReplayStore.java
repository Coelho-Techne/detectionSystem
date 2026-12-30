package com.coelhotechne.detection_system_home_api.sensor.security;

import com.coelhotechne.detection_system_home_api.cluster.config.ClusterProperties;
import lombok.extern.log4j.Log4j2;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Clock;
import java.time.Duration;

@Log4j2
@Component
@ConditionalOnProperty(name = "cluster.enabled",havingValue = "true")
public class JdbcSensorReplayStore implements SensorReplayStore {

    static final Duration TAKEOVER = Duration.ofSeconds(30);

    private final JdbcTemplate jdbc;
    private final TransactionTemplate template;
    private final String owner;
    private final Clock clock;

    public JdbcSensorReplayStore(JdbcTemplate jdbc, PlatformTransactionManager transactionManager,
                                 ClusterProperties clusterProperties, Clock clock){
        this.jdbc = jdbc;
        this.template = new TransactionTemplate(transactionManager);
        this.template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        this.owner = clusterProperties.nodeId();
        this.clock = clock;
    }


    @Override
    public boolean claim(String replayKey, long epochSeconds) {
        long now = clock.instant().getEpochSecond();
        try {
            template.executeWithoutResult(s -> jdbc.update(
                    "insert into sensor_replay_seen (replay_key, seen_epoch, owner, claimed_at, confirmed) values (?, ?, ?, ?, false)",
                    replayKey,epochSeconds,owner,now
            ));
            return true;
        }catch (DuplicateKeyException ex){
            Integer taken = template.execute(s -> jdbc.update("""
                     update sensor_replay_seen set owner = ?, claimed_at = ?
                     where replay_key = ? and confirmed = false and (owner = ? or claimed_at < ?)
                    """,owner,now,replayKey,owner,now - TAKEOVER.toSeconds()));
            return taken!=null && taken == 1;
        }
    }

    @Override
    public void confirm(String replayKey) {

        try {
            template.executeWithoutResult(s -> jdbc.update("update sensor_replay_seen set confirmed = true where replay_key = ?",replayKey));
        }catch (RuntimeException e){
            log.warn("Replay store: could not confirm {} ({})",replayKey,e.getMessage());
        }
    }

    @Override
    public void release(String replayKey) {
        try {
            template.executeWithoutResult(s->jdbc.update("" +
                    "delete from sensor_replay_seen where replay_key = ? and owner = ? and confirmed = false",replayKey,owner));
        }catch (RuntimeException e){
            log.warn("Replay store: could not release {} ({})",replayKey,e.getMessage());
        }
    }

    @Override
    public int purgeOlderThan(long olderThanEpochSeconds) {
        Integer n = template.execute(s -> jdbc.update("delete from sensor_ replay_seen where seen_epoch < ?",olderThanEpochSeconds));
        return n == null ? 0 : n;
    }
}
