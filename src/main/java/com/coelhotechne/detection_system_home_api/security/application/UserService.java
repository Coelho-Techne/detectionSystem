package com.coelhotechne.detection_system_home_api.security.application;

import com.coelhotechne.detection_system_home_api.security.api.dto.PasswordChangeRequest;
import com.coelhotechne.detection_system_home_api.security.api.dto.UserCreateRequest;
import com.coelhotechne.detection_system_home_api.security.api.dto.UserResponse;
import com.coelhotechne.detection_system_home_api.security.api.dto.UserUpdateRequest;
import com.coelhotechne.detection_system_home_api.security.domain.User;
import com.coelhotechne.detection_system_home_api.security.domain.enums.Role;
import com.coelhotechne.detection_system_home_api.security.event.SessionRevocationEvent;
import com.coelhotechne.detection_system_home_api.security.exceptions.UserConflictException;
import com.coelhotechne.detection_system_home_api.security.exceptions.UserEmailNotFoundException;
import com.coelhotechne.detection_system_home_api.security.exceptions.UserNotFoundException;
import com.coelhotechne.detection_system_home_api.security.infrastructure.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Log4j2
@Service
@RequiredArgsConstructor
public class UserService {

    static final int BCRYPT_MAX_BYTES = 72;

    private final Clock clock;
    private final PasswordEncoder encoder;
    private final UserRepository repository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public Page<UserResponse>listUserPage(Pageable pageable){
        return repository.findAll(pageable).map(UserResponse::from);
    }
    @Transactional(readOnly = true)
    public List<UserResponse> listUser(){
        return repository.findAll().stream().map(UserResponse::from).toList();
    }
    @Transactional
    public UserResponse getUserId(UUID uuid){
        return UserResponse.from(requireUser(uuid));
    }
    @Transactional
    public UserResponse createUser(UserCreateRequest request){
        String email = normalize(request.email());
        if (repository.existsByEmail(email)){
            throw new UserConflictException(HttpStatus.CONFLICT,"E-mail already registered!");
        }
        User user = new User();
        user.setEmail(email);
        user.setPasswordHash(encode(request.password()));
        user.setRole(request.role());
        user.setFullName(request.fullName());
        user.setEnabled(true);
        User saved = repository.save(user);
        log.info("User with e-mail: {} created with role: {}",email,request.role());
        return UserResponse.from(saved);
    }
    @Transactional
    public UserResponse updateUser(UUID uuid, UserUpdateRequest request){
        User user = requireUser(uuid);
        boolean losesAdmin = user.getRole() ==
                Role.ADMIN && user.isEnabled() &&
                ((request.role() !=null && request.role() !=Role.ADMIN)
                        || Boolean.FALSE.equals(request.enabled()));

        if (losesAdmin && repository.countByRoleAndEnabledTrue(Role.ADMIN)<=1){
            throw new UserConflictException(HttpStatus.CONFLICT,"Cannot remove or disable the last active ADMIN");
        }
        boolean disabling = user.isEnabled() && Boolean.FALSE.equals(request.enabled());
        if (request.role()!=null)user.setRole(request.role());
        if (request.enabled()!=null)user.setEnabled(request.enabled());
        if (disabling){revoke(user,"account disabled");}
        if (request.fullName()!=null)user.setFullName(request.fullName());
        return UserResponse.from(repository.saveAndFlush(user));
    }
    @Transactional(readOnly = true)
    public UserResponse me(String email) {
        return UserResponse.from(requireEmail(email));
    }
    @Transactional
    public void changeOwnPassword(String email, PasswordChangeRequest request){
        User user = requireEmail(email);
        if (request.currentPassword() == null || !encoder.matches(request.currentPassword(),user.getPasswordHash())){
            throw new UserConflictException(HttpStatus.UNPROCESSABLE_CONTENT,"Current password does not match");
        }
        user.setPasswordHash(encode(request.newPassword()));
        revoke(user,"password changed");
    }
    @Transactional
    public void resetPassword(UUID uuid, PasswordChangeRequest request){
        User user = requireUser(uuid);
        user.setPasswordHash(encode(request.newPassword()));
        revoke(user,"password reset");
        log.info("Password reset for user with e-mail: {}",user.getEmail());
    }

    private String encode(String rawPassword){
        if (rawPassword!=null && rawPassword.getBytes(StandardCharsets.UTF_8).length>BCRYPT_MAX_BYTES){
            throw new UserConflictException(HttpStatus.BAD_REQUEST,"Password must be at most "+BCRYPT_MAX_BYTES+" bytes (UTF-8)");
        }
        return encoder.encode(rawPassword);
    }
    private void revoke(User user,String reason){
        user.revokeIssuedTokens(clock.instant());
        eventPublisher.publishEvent(SessionRevocationEvent.of(user.getEmail(),reason));
    }
    private User requireUser(UUID uuid){
        return repository.findById(uuid)
                .orElseThrow(()-> new UserNotFoundException(uuid," User ID not found"));
    }
    static String normalize(String email){
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private User requireEmail(String email){
        return repository.findByEmail(email).orElseThrow(()-> new UserEmailNotFoundException(email,"E-mail not found!"));
    }
}
