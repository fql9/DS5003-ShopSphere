package com.shop.service;

import at.favre.lib.crypto.bcrypt.BCrypt;
import com.shop.dto.LoginRequest;
import com.shop.dto.RegisterRequest;
import com.shop.dto.UserResponse;
import com.shop.enums.UserRole;
import com.shop.model.User;
import com.shop.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final EmailService emailService;

    public boolean register(RegisterRequest req) {
        if (!StringUtils.hasText(req.getEmail()) || !StringUtils.hasText(req.getPassword())) return false;
        if (userRepository.existsByEmail(req.getEmail().trim().toLowerCase())) return false;
        User user = new User();
        user.setName(req.getName().trim());
        user.setEmail(req.getEmail().trim().toLowerCase());
        user.setPassword(BCrypt.withDefaults().hashToString(12, req.getPassword().toCharArray()));
        user.setRole(UserRole.CUSTOMER);
        userRepository.save(user);
        // Send welcome email after registration
        emailService.sendWelcomeMail(user.getName(), user.getEmail());
        return true;
    }

//    public User login(LoginRequest req) {
        if (!StringUtils.hasText(req.getEmail()) || !StringUtils.hasText(req.getPassword())) {
            return null;
        }

        return userRepository.findByEmail(req.getEmail().trim().toLowerCase())
                .filter(user -> StringUtils.hasText(user.getPassword()))
                .filter(user -> "ACTIVE".equalsIgnoreCase(user.getStatus()))
                .filter(user -> BCrypt.verifyer()
                        .verify(req.getPassword().toCharArray(), user.getPassword()).verified)
                .orElse(null);
    }

    public Optional<User> findById(Long id) {
        return userRepository.findById(id);
    }

    public List<UserResponse> listAll() {
        return userRepository.findAll().stream().map(this::toResponse).collect(Collectors.toList());
    }

    public boolean updateStatus(Long id, String status) {
        return userRepository.findById(id).map(u -> {
            u.setStatus(status);
            userRepository.save(u);
            return true;
        }).orElse(false);
    }

    public UserResponse toResponse(User u) {
        return new UserResponse(u.getId(), u.getName(), u.getEmail(), u.getRole(), u.getStatus());
    }
}
