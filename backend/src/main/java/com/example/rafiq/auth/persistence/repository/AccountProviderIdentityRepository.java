package com.example.rafiq.auth.persistence.repository;

import com.example.rafiq.auth.persistence.entity.AccountProviderIdentityEntity;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountProviderIdentityRepository
    extends JpaRepository<AccountProviderIdentityEntity, UUID> {

  Optional<AccountProviderIdentityEntity> findByProviderAndProviderSubject(
      String provider, String providerSubject);
}
