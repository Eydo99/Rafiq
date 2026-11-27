package com.example.rafiq.auth.persistence.repository;

import com.example.rafiq.auth.persistence.entity.RoleEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoleRepository extends JpaRepository<RoleEntity, String> {}
