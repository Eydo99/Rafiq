package com.example.rafiq.auth.persistence;


import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Column;
import jakarta.persistence.GenerationType;
import jakarta.persistence.PrePersist;

import java.time.Instant;
import java.util.UUID;

//An entity is a Java object JPA maps to a database row.
@Entity
@Table(name= "app_user")
public class ApplicationUserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name="original_email",nullable = false,length =254)
    private String originalEmail;

    @Column(name="canonical_email",nullable = false,length =254)
    private String canonicalEmail;

    @Column(name="created_at",nullable = false,updatable = false)
    private Instant createdAt;

    protected ApplicationUserEntity() {}

    public ApplicationUserEntity(String originalEmail, String canonicalEmail) {
        this.originalEmail = originalEmail;
        this.canonicalEmail = canonicalEmail;
    }

    @PrePersist
    void initializeCreatedAt() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    public UUID getId() {
        return id;
    }

    public String getOriginalEmail() {
        return originalEmail;
    }
    public String getCanonicalEmail() {
        return canonicalEmail;
    }
}
