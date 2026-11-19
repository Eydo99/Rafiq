package com.example.rafiq.auth.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ApplicationUserRepository extends JpaRepository<ApplicationUserEntity, UUID> {

      Optional<ApplicationUserEntity> findByCanonicalEmail(String canonicalEmail);

      boolean existsByCanonicalEmail(String canonicalEmail);
}
