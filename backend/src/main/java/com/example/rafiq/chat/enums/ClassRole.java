package com.example.rafiq.chat.enums;

public enum ClassRole {
  LEADER,
  CO_LEADER,
  MODERATOR,
  MEMBER;

  public boolean canManageAnnouncements() {
    return this == LEADER || this == CO_LEADER || this == MODERATOR;
  }
}
