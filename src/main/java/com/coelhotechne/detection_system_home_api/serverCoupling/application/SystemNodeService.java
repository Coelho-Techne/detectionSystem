package com.coelhotechne.detection_system_home_api.serverCoupling.application;

import com.coelhotechne.detection_system_home_api.serverCoupling.api.dto.SystemNodeCreatedResponse;
import com.coelhotechne.detection_system_home_api.serverCoupling.api.dto.SystemNodeRegisterRequest;
import com.coelhotechne.detection_system_home_api.serverCoupling.api.dto.SystemNodeResponse;
import com.coelhotechne.detection_system_home_api.serverCoupling.api.dto.SystemNodeUpdateRequest;
import com.coelhotechne.detection_system_home_api.serverCoupling.domain.SystemNode;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SystemNodeService{
    List<SystemNodeResponse> listAll();
    Page<SystemNodeResponse>listPage(Pageable pageable);
    SystemNodeResponse getNode(UUID nodeId);
    SystemNodeCreatedResponse createNode(SystemNodeRegisterRequest request);
    SystemNodeResponse updateNode(UUID nodeId, SystemNodeUpdateRequest request);
    void deleteNode(UUID nodeId);
    //::::::::::::::::::::::::::::::::: Until :::::::::::::::::::::::::::::::::
    SystemNodeCreatedResponse rotateKey(UUID nodeId);
    SystemNodeResponse resetMachineBinding(UUID nodeId);
    SystemNode requireNode(UUID nodeId);
    Optional<String> identifierOf(UUID nodeId);
}
