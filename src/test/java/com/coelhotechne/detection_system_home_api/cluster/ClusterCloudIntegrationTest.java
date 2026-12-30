package com.coelhotechne.detection_system_home_api.cluster;

import com.coelhotechne.detection_system_home_api.cluster.domain.ServerClusterNode;
import com.coelhotechne.detection_system_home_api.cluster.domain.enums.CloudProvider;
import com.coelhotechne.detection_system_home_api.cluster.domain.enums.NodeStatus;
import com.coelhotechne.detection_system_home_api.cluster.infrastructure.ServerNodeRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.bootstrap.admin-email=admin@cloud.local",
        "app.bootstrap.admin-password=admin-password-cloud",
        "cluster.enabled=true",
        "cluster.node-id=cloud-a",
        "cluster.heartbeat-interval=1h",
        "cluster.node-timeout=2h",
        "cluster.node-retention=3h",
        "cluster.cloud.provider=aws",
        "cluster.cloud.region=sa-east-1",
        "cluster.cloud.zone=sa-east-1b",
        "cluster.cloud.instance-id=pod-cloud-a"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ClusterCloudIntegrationTest {
    @Autowired
    MockMvc mvc;
    @Autowired
    ServerNodeRepository nodes;
    @Autowired
    PlatformTransactionManager txManager;

    @Test
    void nodeRecordsWhereItRunsAndOldGoneNodesArePurged()throws Exception{
        ServerClusterNode self = nodes.findById("cloud-a").orElseThrow();
        assertThat(self.getCloudProvider()).isEqualTo(CloudProvider.AWS);
        assertThat(self.getRegion()).isEqualTo("sa-east-1");
        assertThat(self.getZone()).isEqualTo("sa-east-1b");
        assertThat(self.getInstanceId()).isEqualTo("pod-cloud-a");
        assertThat(self.getOsFamily()).isNotNull();
        assertThat(self.getCpuCores()).isPositive();

        String token = JsonPath.read(mvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"admin@cloud.local\",\"password\":\"admin-password-cloud\"}"))
                .andReturn().getResponse().getContentAsString(),"$.token");

        mvc.perform(get("/api/v1/cluster/nodes").header(HttpHeaders.AUTHORIZATION,"Bearer "+token))
                .andExpect(status().isOk()).andExpect(jsonPath("$[?(@.node_id=='cloud-a')].self").value(true))
                .andExpect(jsonPath("$[?(@.node_id=='cloud-a')].zone").value("se-east-1b"));

        mvc.perform(get("/actuator/health/readiness")).andExpect(status().isOk());

        TransactionTemplate tx = new TransactionTemplate(txManager);
        Instant longAgo = Instant.now().minus(Duration.ofDays(2));
        tx.executeWithoutResult(s->{
            ServerClusterNode old = new ServerClusterNode("pod-gone","old",longAgo);
            old.leave(longAgo);
            nodes.save(old);
            nodes.save(new ServerClusterNode("pod-recent","recent",Instant.now()));
        });

        Integer purged = tx.execute(s-> nodes.deleteGone(Instant.now()
                .minus(Duration.ofHours(3)),EnumSet.of(NodeStatus.LEFT,NodeStatus.DOWN)));
        assertThat(purged).isEqualTo(1);
        assertThat(nodes.findById("pod-gone")).isEmpty();
        assertThat(nodes.findById("pod-recent")).isPresent();
    }
}
