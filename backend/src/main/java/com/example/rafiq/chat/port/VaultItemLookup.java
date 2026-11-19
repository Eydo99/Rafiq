package com.example.rafiq.chat.port;

import com.example.rafiq.chat.enums.VaultItemStatus;
import com.example.rafiq.chat.port.portModels.VaultItemSummary;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Looks up Class Vault items attached to chat messages so chat only stores item IDs, never files.
 * Backed by the Class Vault module in production.
 */
public interface VaultItemLookup {


    /**
     * Fetches display metadata for a vault item card.
     */
    Optional<VaultItemSummary> findById(UUID itemId);

    /**
     * Verifies that the vault item exists and belongs to the specified class.
     */
    boolean belongsToClass(UUID itemId, UUID classId);
}