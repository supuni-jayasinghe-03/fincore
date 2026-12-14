package com.fincore.fincore_platform.security.repository;

import com.fincore.fincore_platform.security.entity.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface UserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByEmail(String email);

    Optional<AppUser> findByExternalId(UUID externalId);

    boolean existsByEmail(String email);
}
