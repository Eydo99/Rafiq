package com.example.rafiq.auth.persistence.repository;

import com.example.rafiq.auth.persistence.entity.PasswordCredentialEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PasswordCredentialRepository
    extends JpaRepository<PasswordCredentialEntity, UUID> {
  Optional<PasswordCredentialEntity> findByUserId(UUID userId);
}
