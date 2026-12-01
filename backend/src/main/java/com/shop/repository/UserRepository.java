package com.shop.repository;

import com.shop.enums.UserRole;
import com.shop.model.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    long countByRoleAndStatus(UserRole role, String status);

    long countByRole(UserRole role);

    List<User> findAllByOrderByIdAsc();
}
