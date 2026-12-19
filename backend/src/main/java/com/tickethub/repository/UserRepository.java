package com.tickethub.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import com.tickethub.entity.AppRole;
import com.tickethub.entity.User;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByKeycloakIdAndDeletedAtIsNull(String keycloakId);

    Optional<User> findByIdAndDeletedAtIsNull(Long id);

    List<User> findByTeamIdAndDeletedAtIsNull(Long teamId);

    Page<User> findByDeletedAtIsNullAndNameContainingIgnoreCase(String name, Pageable pageable);

    Page<User> findByTeamIdAndDeletedAtIsNullAndNameContainingIgnoreCase(Long teamId, String name, Pageable pageable);

    long countByTeamIdAndActiveTrueAndDeletedAtIsNull(Long teamId);

    boolean existsByEmailIgnoreCaseAndDeletedAtIsNull(String email);

    List<User> findByAppRoleAndActiveTrueAndDeletedAtIsNullOrderByName(AppRole appRole);
}
