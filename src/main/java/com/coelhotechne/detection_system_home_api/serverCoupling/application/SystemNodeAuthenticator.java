package com.coelhotechne.detection_system_home_api.serverCoupling.application;

import com.coelhotechne.detection_system_home_api.globalClass.security.AccessKeyHasher;
import com.coelhotechne.detection_system_home_api.serverCoupling.infrastructure.SystemNodeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;

@Log4j2
@Service
@RequiredArgsConstructor
public class SystemNodeAuthenticator {
    private final AccessKeyHasher hasher;
    private final SystemNodeRepository repository;

    @Transactional(readOnly = true)
    public Optional<SystemNodePrincipal>authenticate(UUID nodeId,String rawKey){
        if (nodeId== null|| rawKey == null|| rawKey.isBlank()){
            return Optional.empty();
        }

        Optional<SystemNodePrincipal>principal = repository
                .findById(nodeId)
                .filter(n -> n.isEnabled())
                .filter(n-> hasher.matches(rawKey,n.accessKeyHash()))
                .map(n -> new
                        SystemNodePrincipal(n.getUuid(),
                        n.getNodeIdentifier(),
                        n.getNodeRole()));
        if(principal.isEmpty()){
            log.warn("System node authentication failed for {}",nodeId);
        }
        return principal;
    }
}
