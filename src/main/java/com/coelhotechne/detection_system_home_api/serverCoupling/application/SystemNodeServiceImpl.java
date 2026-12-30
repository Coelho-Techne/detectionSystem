package com.coelhotechne.detection_system_home_api.serverCoupling.application;

import com.coelhotechne.detection_system_home_api.device.api.dto.auth.DeviceKeyGenerator;
import com.coelhotechne.detection_system_home_api.globalClass.security.AccessKeyHasher;
import com.coelhotechne.detection_system_home_api.serverCoupling.api.dto.*;
import com.coelhotechne.detection_system_home_api.serverCoupling.domain.SystemNode;
import com.coelhotechne.detection_system_home_api.serverCoupling.domain.enums.SystemNodeRole;
import com.coelhotechne.detection_system_home_api.serverCoupling.event.SystemNodeRemovedEvent;
import com.coelhotechne.detection_system_home_api.serverCoupling.exceptions.SystemNodeIdentifierConflictException;
import com.coelhotechne.detection_system_home_api.serverCoupling.exceptions.SystemNodeNotFoundException;
import com.coelhotechne.detection_system_home_api.serverCoupling.infrastructure.SystemNodeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

@Log4j2
@Service
@RequiredArgsConstructor
public class SystemNodeServiceImpl implements SystemNodeService{
    private final Clock clock;
    private final SystemNodeMapper mapper;
    private final SystemNodeRepository repository;
    private final DeviceKeyGenerator keyGenerator;
    private final AccessKeyHasher accessKeyHasher;
    private final ApplicationEventPublisher eventPublisher;


    @Override
    @Transactional(readOnly = true)
    public List<SystemNodeResponse> listAll() {
        return repository.findAll().stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<SystemNodeResponse> listPage(Pageable pageable) {
        return repository.findAll(pageable).map(this::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public SystemNodeResponse getNode(UUID nodeId) {
        return toResponse(requireNode(nodeId));
    }

    @Override
    public SystemNodeCreatedResponse createNode(SystemNodeRegisterRequest request) {
        String identifier = SystemNode.normalizeIdentifier(request.nodeIdentifier());
        if (repository.existsByNodeIdentifier(identifier)){
            throw new SystemNodeIdentifierConflictException(identifier);
        }
        String rawKey = keyGenerator.generate();
        SystemNode node = new SystemNode(identifier,request.nodeRole(),mapper.trimToNull(request.description()),accessKeyHasher.hash(rawKey));
        SystemNode saved = repository.saveAndFlush(node);
        return new SystemNodeCreatedResponse(toResponse(saved),rawKey);
    }

    @Override
    @Transactional
    public SystemNodeResponse updateNode(UUID nodeId, SystemNodeUpdateRequest request) {
        SystemNode node = requireNode(nodeId);
        boolean wasController = node.isEnabled() && node.getNodeRole() == SystemNodeRole.DRONE_CONTROLLER;
        node.update(mapper.trimToNull(request.description()),request.nodeRole(),request.enabled());
        boolean isController = node.isEnabled() && node.getNodeRole() == SystemNodeRole.DRONE_CONTROLLER;
        if (wasController && !isController){
            eventPublisher.publishEvent(new SystemNodeRemovedEvent(nodeId,false));
        }
        return toResponse(repository.saveAndFlush(node));
    }

    @Override
    @Transactional
    public void deleteNode(UUID nodeId) {
        SystemNode node = requireNode(nodeId);
        eventPublisher.publishEvent(new SystemNodeRemovedEvent(nodeId,true));
        repository.delete(node);
        log.info("System node {} deleted",nodeId);
    }

    @Override
    @Transactional
    public SystemNodeCreatedResponse rotateKey(UUID nodeId) {
     SystemNode node = requireNode(nodeId);
     String rawKey = keyGenerator.generate();
     node.issueAccessKey(accessKeyHasher.hash(rawKey));
     log.info("Access key rotated for system node {}",nodeId);
     return new SystemNodeCreatedResponse(toResponse(repository.saveAndFlush(node)),rawKey);
    }

    @Override
    @Transactional
    public SystemNodeResponse resetMachineBinding(UUID nodeId) {
        SystemNode node = requireNode(nodeId);
        node.resetMachineBinding();
        log.info("Machine binding reset for system node {}",nodeId);
        return toResponse(repository.saveAndFlush(node));
    }

    @Override
    public SystemNode requireNode(UUID nodeId) {
        return repository
                .findById(nodeId)
                .orElseThrow(()-> new SystemNodeNotFoundException(nodeId));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<String> identifierOf(UUID nodeId) {
        return nodeId == null ? Optional.empty() : repository.findById(nodeId).map(SystemNode::getNodeIdentifier);
    }

    private SystemNodeResponse toResponse(SystemNode node) {
        return mapper.toResponse(node, LocalDate.now(clock));
    }
}
