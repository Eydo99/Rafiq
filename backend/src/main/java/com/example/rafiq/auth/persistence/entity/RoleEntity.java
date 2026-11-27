package com.example.rafiq.auth.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "app_role")
public class RoleEntity {
  @Id
  @Column(name = "role_code", nullable = false, length = 30)
  private String roleCode;

  protected RoleEntity() {}

  public RoleEntity(String roleCode) {
    this.roleCode = roleCode;
  }

  public String getRoleCode() {
    return roleCode;
  }
}
