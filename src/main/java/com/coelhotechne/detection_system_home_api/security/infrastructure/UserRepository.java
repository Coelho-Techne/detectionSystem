package com.coelhotechne.detection_system_home_api.security.infrastructure;

import com.coelhotechne.detection_system_home_api.security.domain.User;
import com.coelhotechne.detection_system_home_api.security.domain.enums.Role;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByEmail(String email);
    boolean existsByEmail(String email);
    long countByRoleAndEnabledTrue(Role role);
}
