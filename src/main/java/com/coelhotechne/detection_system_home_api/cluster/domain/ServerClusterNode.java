package com.coelhotechne.detection_system_home_api.cluster.domain;


import com.coelhotechne.detection_system_home_api.cluster.config.CloudEnvironment;
import com.coelhotechne.detection_system_home_api.cluster.domain.enums.CloudProvider;
import com.coelhotechne.detection_system_home_api.cluster.domain.enums.ClusterRuntime;
import com.coelhotechne.detection_system_home_api.cluster.domain.enums.NodeStatus;
import com.coelhotechne.detection_system_home_api.globalClass.host.CpuArchitecture;
import com.coelhotechne.detection_system_home_api.globalClass.host.OsFamily;
import com.coelhotechne.detection_system_home_api.globalClass.host.RuntimeHost;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Getter
@Entity
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "cluster_node",indexes = @Index(name = "idx_cluster_node_status",
        columnList = "status, last_heartbeat"))
public class ServerClusterNode {
    @Id
    @Column(name = "node_id",length = 64)
    private String nodeId;
    @Column(name = "host")
    private String host;
    @Column(name = "started_at",nullable = false)
    private Instant startedAt;
    @Column(name = "last_heartbeat",nullable = false)
    private Instant lastHeartbeat;

    @Enumerated(EnumType.STRING)
    @Column(name = "status",nullable = false,length = 10)
    private NodeStatus status;

    // ---- 24/11: onde a instância roda (nuvem) e em que máquina/SO. Gravado no registro e a cada reinício ----
    @Enumerated(EnumType.STRING)
    @Column(name = "cloud_provider", length = 20)
    private CloudProvider cloudProvider;
    @Enumerated(EnumType.STRING)
    @Column(name = "runtime", length = 30)
    private ClusterRuntime runtime;
    @Column(name = "region", length = 64)
    private String region;
    @Column(name = "zone", length = 64)
    private String zone;
    @Column(name = "instance_id", length = 128)
    private String instanceId;
    @Column(name = "namespace", length = 63)
    private String namespace;
    @Enumerated(EnumType.STRING)
    @Column(name = "os_family", length = 20)
    private OsFamily osFamily;
    @Column(name = "os_name", length = 100)
    private String osName;
    @Column(name = "os_version", length = 100)
    private String osVersion;
    @Enumerated(EnumType.STRING)
    @Column(name = "architecture", length = 20)
    private CpuArchitecture architecture;
    @Column(name = "cpu_cores")
    private Integer cpuCores;
    @Column(name = "max_memory_mb")
    private Long maxMemoryMb;
    @Column(name = "java_version", length = 40)
    private String javaVersion;
    @Column(name = "app_version", length = 40)
    private String appVersion;


    public ServerClusterNode(String nodeId, String host, Instant now){
        this.nodeId = nodeId;
        this.host = host;
        this.startedAt = now;
        this.lastHeartbeat = now;
        this.status = NodeStatus.UP;
    }

    public void describe(CloudEnvironment environment, RuntimeHost host,String appVersion){
        if (environment!= null){
            this.cloudProvider = environment.provider();
            this.runtime = environment.runtime();
            this.region = environment.region();
            this.zone = environment.zone();
            this.instanceId = environment.instanceId();
            this.namespace = environment.namespace();
        }

        if (host !=null){
            this.osFamily = host.osFamily();
            this.osName = clip(host.osName(),100);
            this.osVersion = clip(host.osVersion(),100);
            this.architecture = host.architecture();
            this.cpuCores = host.cpuCores();
            this.maxMemoryMb = host.maxMemoryMb();
            this.javaVersion = clip(host.javaVersion(), 40);
        }
        this.appVersion = clip(appVersion,40);
    }
    public void heartbeat(Instant now){
        this.lastHeartbeat = now;
        this.status = NodeStatus.UP;
    }
    public void restart(String host, Instant now){
        this.host = host;
        this.startedAt = now;
        heartbeat(now);
    }
    public void leave(Instant now){
        this.lastHeartbeat = now;
        this.status = NodeStatus.LEFT;
    }
    private static String clip(String value, int max){
        return value == null || value.length() <= max ? value : value.substring(0,max);
    }
}
