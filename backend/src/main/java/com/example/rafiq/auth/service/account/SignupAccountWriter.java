package com.example.rafiq.auth.service.account;

import com.example.rafiq.auth.persistence.entity.ApplicationUserEntity;
import com.example.rafiq.auth.persistence.entity.PasswordCredentialEntity;
import com.example.rafiq.auth.persistence.entity.RoleEntity;
import com.example.rafiq.auth.persistence.repository.ApplicationUserRepository;
import com.example.rafiq.auth.persistence.repository.PasswordCredentialRepository;
import com.example.rafiq.auth.persistence.repository.RoleRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SignupAccountWriter {

  private final ApplicationUserRepository userRepo;
  private final PasswordCredentialRepository passwordRepo;
  private final RoleRepository roleRepo;
  private final PasswordEncoder passwordEncoder;

  public SignupAccountWriter(
      ApplicationUserRepository userRepo,
      PasswordCredentialRepository passwordRepo,
      RoleRepository roleRepo,
      PasswordEncoder passwordEncoder) {
    this.userRepo = userRepo;
    this.passwordRepo = passwordRepo;
    this.roleRepo = roleRepo;
    this.passwordEncoder = passwordEncoder;
  }

  /*
  @Transactional keeps the user and credential saves together:
  if either fails, both roll back. The database’s unique constraint is still the final protection if two requests race;
   */
  @Transactional
  public void create(
      String originalEmail, String canonicalEmail, String password, String username) {
    writeAccount(originalEmail, canonicalEmail, passwordEncoder.encode(password), username);
  }

  @Transactional
  public ApplicationUserEntity createWithPasswordHash(
      String originalEmail, String canonicalEmail, String passwordHash, String username) {
    return writeAccount(originalEmail, canonicalEmail, passwordHash, username);
  }

  private ApplicationUserEntity writeAccount(
      String originalEmail, String canonicalEmail, String passwordHash, String username) {
    RoleEntity studentRole =
        roleRepo
            .findById("STUDENT")
            .orElseThrow(() -> new IllegalStateException("STUDENT role is missing"));

    ApplicationUserEntity user = new ApplicationUserEntity(originalEmail, canonicalEmail, username);
    user.addRole(studentRole);
    userRepo.saveAndFlush(user);

    passwordRepo.save(new PasswordCredentialEntity(user, passwordHash));
    return user;
  }
}
