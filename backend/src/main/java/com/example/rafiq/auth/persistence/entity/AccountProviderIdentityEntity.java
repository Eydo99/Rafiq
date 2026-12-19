package com.example.rafiq.auth.persistence.entity;

import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "account_provider_identity")
public class AccountProviderIdentityEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  @Column(name = "id")
  private UUID id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_id", nullable = false)
  private ApplicationUserEntity applicationUser;

  @Column(name = "provider", nullable = false, length = 30)
  private String provider;

  @Column(name = "provider_subject", nullable = false, length = 255)
  private String providerSubject;

  protected AccountProviderIdentityEntity() {}

  public AccountProviderIdentityEntity(
      ApplicationUserEntity applicationUser, String provider, String providerSubject) {
    this.applicationUser = applicationUser;
    this.provider = provider;
    this.providerSubject = providerSubject;
  }

  public UUID getId() {
    return id;
  }

  public String getProvider() {
    return provider;
  }

  public ApplicationUserEntity getApplicationUser() {
    return applicationUser;
  }

  public String getProviderSubject() {
    return providerSubject;
  }
}
