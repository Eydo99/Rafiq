package com.example.rafiq.chat.repository;

import com.example.rafiq.chat.persistence.ChatModerationLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ChatModerationLogRepository extends JpaRepository<ChatModerationLog, UUID> {}
