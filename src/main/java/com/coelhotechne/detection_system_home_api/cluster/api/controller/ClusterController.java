package com.coelhotechne.detection_system_home_api.cluster.api.controller;


import com.coelhotechne.detection_system_home_api.cluster.api.dto.ClusterNodeResponse;
import com.coelhotechne.detection_system_home_api.cluster.application.ClusterCoordinator;
import com.coelhotechne.detection_system_home_api.cluster.config.CloudEnvironment;
import jakarta.persistence.Table;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@Table(name = "Cluster")
@RequiredArgsConstructor
@RequestMapping(value = "/api/v1/cluster",produces = MediaType.APPLICATION_JSON_VALUE)
public class ClusterController {

    private final ClusterCoordinator coordinator;

    @PreAuthorize(ClusterAccess.EDIT)
    @GetMapping("/nodes")
    public ResponseEntity<List<ClusterNodeResponse>>nodes(){
        if (!coordinator.isEnabled()){
            return ResponseEntity.ok(List.of());
        }
        String self = coordinator.nodeId();
        return ResponseEntity.ok(coordinator.allNodes().stream().map(n -> ClusterNodeResponse.of(n,self)).toList());
    }

    @PreAuthorize(ClusterAccess.EDIT)
    @GetMapping("/self")
    public ResponseEntity<?>self(){
        CloudEnvironment cloud = coordinator.cloud();
        if (coordinator.isEnabled()){
            var node = coordinator.self();
            if (node.isPresent()){
                return ResponseEntity.ok(ClusterNodeResponse.of(node.get(),coordinator.nodeId()));
            }
        }
        return ResponseEntity.ok(Map.of(
                "node_id", coordinator.nodeId(),
                "cluster_enabled", coordinator.isEnabled(),
                "cloud_provider", cloud.provider(),
                "runtime", cloud.runtime(),
                "region", String.valueOf(cloud.region()),
                "zone", String.valueOf(cloud.zone())
        ));
    }

}
