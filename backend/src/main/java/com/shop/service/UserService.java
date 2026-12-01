package com.shop.service;

import com.shop.dto.RegisterRequest;
import com.shop.dto.UserResponse;
import com.shop.enums.UserRole;
import com.shop.event.UserRegisteredEvent;
import com.shop.exception.ConflictException;
import com.shop.exception.ResourceNotFoundException;
import com.shop.model.User;
import com.shop.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataAccessException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ApplicationEventPublisher events;

    public static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    @Transactional
    public UserResponse register(RegisterRequest req) {
        String email = normalizeEmail(req.email());
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("EMAIL_TAKEN", "Email already exists");
        }
        User user = new User();
        user.setName(req.name().trim());
        user.setEmail(email);
        user.setPhone(req.phone() == null || req.phone().isBlank() ? null : req.phone().trim());
        user.setPassword(passwordEncoder.encode(req.password()));
        user.setRole(UserRole.CUSTOMER);
        user.setStatus(User.STATUS_ACTIVE);
        try {
            user = userRepository.saveAndFlush(user);
        } catch (DataAccessException ex) {
            throw new ConflictException("EMAIL_TAKEN", "Email already exists");
        }
        events.publishEvent(new UserRegisteredEvent(user.getId(), user.getName(), user.getEmail()));
        return UserResponse.from(user);
    }

    /** Credential check usable outside the AuthenticationManager (e.g. scripts/tests). */
    @Transactional(readOnly = true)
    public Optional<User> verifyCredentials(String email, String rawPassword) {
        return userRepository.findByEmail(normalizeEmail(email))
                .filter(u -> User.STATUS_ACTIVE.equals(u.getStatus()))
                .filter(u -> passwordEncoder.matches(rawPassword, u.getPassword()));
    }

    @Transactional(readOnly = true)
    public Optional<User> findById(Long id) {
        return userRepository.findById(id);
    }

    @Transactional(readOnly = true)
    public UserResponse getResponse(Long id) {
        return userRepository.findById(id).map(UserResponse::from)
                .orElseThrow(() -> ResourceNotFoundException.of("User", id));
    }

    @Transactional(readOnly = true)
    public List<UserResponse> listAll() {
        return userRepository.findAllByOrderByIdAsc().stream().map(UserResponse::from).toList();
    }

    /** Blocks/unblocks a user. An admin may not block themselves or the last active admin. */
    @Transactional
    public UserResponse updateStatus(Long targetId, String status, Long actorUserId) {
        User target = userRepository.findById(targetId)
                .orElseThrow(() -> ResourceNotFoundException.of("User", targetId));
        if (!User.STATUS_ACTIVE.equals(status) && !User.STATUS_BLOCKED.equals(status)) {
            throw new IllegalArgumentException("status must be ACTIVE or BLOCKED");
        }
        if (User.STATUS_BLOCKED.equals(status)) {
            if (target.getId().equals(actorUserId)) {
                throw new ConflictException("SELF_BLOCK", "You cannot block your own account");
            }
            if (target.getRole() == UserRole.ADMIN && User.STATUS_ACTIVE.equals(target.getStatus())
                    && userRepository.countByRoleAndStatus(UserRole.ADMIN, User.STATUS_ACTIVE) <= 1) {
                throw new ConflictException("LAST_ADMIN", "Cannot block the last active administrator");
            }
        }
        target.setStatus(status);
        return UserResponse.from(userRepository.saveAndFlush(target));
    }

    public UserResponse toResponse(User u) {
        return UserResponse.from(u);
    }
}
