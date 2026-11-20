package com.example.rafiq.auth.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TotpFactorRepository extends JpaRepository<TotpFactorEntity, UUID> {}
