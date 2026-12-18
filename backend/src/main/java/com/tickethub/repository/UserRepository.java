package com.tickethub.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.tickethub.entity.User;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByKeycloakIdAndDeletedAtIsNull(String keycloakId);

    Optional<User> findByIdAndDeletedAtIsNull(Long id);

    List<User> findByTeamIdAndDeletedAtIsNull(Long teamId);

    long countByTeamIdAndActiveTrueAndDeletedAtIsNull(Long teamId);

    boolean existsByEmailIgnoreCaseAndDeletedAtIsNull(String email);
}
