package com.example.rafiq.auth.persistence;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.OneToOne;
import jakarta.persistence.FetchType;
import jakarta.persistence.MapsId;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.PrePersist;



import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name="password_credential")
public class PasswordCredentialEntity {

    @Id
    @Column(name="user_id")
    private UUID userId;

    /*
    @OneToOne:one user has at most one password credential.
    @JoinColumn(name = "user_id"):the relationship uses the user_id column in password_credential to reference the user.
    optional =false and nullable = false: every password credential must have a user.
    @MapsId:the credential uses that user’s ID as its own ID.JPA doesn’t generate a separate credential ID.
    FetchType.LAZY:JPA can defer loading the user relationship until the code needs it.
     */
    @OneToOne(fetch =FetchType.LAZY,optional = false)
    @MapsId
    @JoinColumn(name="user_id",nullable = false)
    private  ApplicationUserEntity applicationUser;

    @Column(name="password_hash",nullable = false,length = 255)
    private String passwordHash;

    @Column(name="created_at",nullable = false,updatable = false)
    private Instant createdAt;

    @PrePersist
    public void initializeCreatedAt() {
        if(createdAt == null) {
            createdAt = Instant.now();
        }
    }

    protected PasswordCredentialEntity() {}

    public PasswordCredentialEntity(ApplicationUserEntity applicationUser, String passwordHash) {
        this.applicationUser = applicationUser;
        this.passwordHash = passwordHash;
    }

    public UUID getUserId() {
        return userId;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public ApplicationUserEntity getApplicationUser() {
        return applicationUser;
    }
}
