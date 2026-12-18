package com.example.rafiq.auth.persistence.repository;

import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

// A repository is the interface Spring Data uses to find and save those entities.
public interface ApplicationUserRepository extends JpaRepository<ApplicationUserEntity, UUID> {

  Optional<ApplicationUserEntity> findByCanonicalEmail(String canonicalEmail);

  Optional<ApplicationUserEntity> findByUsername(String username);

  boolean existsByCanonicalEmail(String canonicalEmail);

  boolean existsByUsername(String username);
}
