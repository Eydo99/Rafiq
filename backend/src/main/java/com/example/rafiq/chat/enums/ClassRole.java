package com.example.rafiq.chat.enums;

public enum ClassRole {
  LEADER,
  MODERATOR,
  MEMBER;

  public boolean canManageAnnouncements() {
    return this == LEADER || this == MODERATOR;
  }
}
