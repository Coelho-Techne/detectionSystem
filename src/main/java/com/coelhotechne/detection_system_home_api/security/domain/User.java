package com.coelhotechne.detection_system_home_api.security.domain;

import com.coelhotechne.detection_system_home_api.globalClass.entities.BaseEntity;
import com.coelhotechne.detection_system_home_api.security.domain.enums.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;


@Getter
@Setter
@Entity
@Table(name = "app_user")
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
public class User extends BaseEntity {

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    @Column(nullable = false)
    private boolean enabled = true;
    @Column
    private String fullName;
    @Column(name = "credentials_changed_at")
    private Instant credentialsChangedAt;

    public void revokeIssuedTokens(Instant now){
        this.credentialsChangedAt = now;
    }
}
