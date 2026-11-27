package com.example.rafiq.auth.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

// An entity is a Java object JPA maps to a database row.
@Entity
@Table(name = "app_user")
public class ApplicationUserEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "original_email", nullable = false, length = 254)
  private String originalEmail;

  @Column(name = "canonical_email", nullable = false, length = 254)
  private String canonicalEmail;

  @Column(name = "username", nullable = false, length = 30)
  private String username;

  /*
  @JoinTable(name = "app_user_role") tells JPA which table stores the links.
  joinColumns = @JoinColumn(name = "user_id") says the user side of that table references app_user.id.
  inverseJoinColumns = ... says the role side uses role_code to reference app_role.role_code. referencedColumnName names that target column explicitly.
  fetch = FetchType.LAZY means JPA won’t load a user’s roles until the code accesses the roles collection.
  new HashSet<>() initializes the collection so signup can safely add a role before saving.
   */
  @ManyToMany(fetch = FetchType.LAZY)
  @JoinTable(
      name = "app_user_role",
      joinColumns = @JoinColumn(name = "user_id"),
      inverseJoinColumns = @JoinColumn(name = "role_code", referencedColumnName = "role_code"))
  private Set<RoleEntity> roles = new HashSet<>();

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected ApplicationUserEntity() {}

  public ApplicationUserEntity(String originalEmail, String canonicalEmail, String username) {
    this.originalEmail = originalEmail;
    this.canonicalEmail = canonicalEmail;
    this.username = username;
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

  public String getUsername() {
    return username;
  }

  public void addRole(RoleEntity role) {
    roles.add(role);
  }

  public Set<RoleEntity> getRoles() {
    return Set.copyOf(roles);
  }
}
