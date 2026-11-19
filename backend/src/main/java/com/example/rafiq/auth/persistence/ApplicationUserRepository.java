package com.example.rafiq.auth.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

//A repository is the interface Spring Data uses to find and save those entities.
public interface ApplicationUserRepository extends JpaRepository<ApplicationUserEntity, UUID> {

      Optional<ApplicationUserEntity> findByCanonicalEmail(String canonicalEmail);

      boolean existsByCanonicalEmail(String canonicalEmail);

      boolean existsByUsername(String username);
}
