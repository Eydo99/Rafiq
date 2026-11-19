package com.example.rafiq.chat.port.stub;
import com.example.rafiq.chat.enums.VaultItemStatus;
import com.example.rafiq.chat.port.VaultItemLookup;
import com.example.rafiq.chat.port.portModels.VaultItemSummary;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Component
@Profile("dev")
public class DevVaultItemLookup implements VaultItemLookup {

    private static final Map<UUID, VaultItemSummary> ITEMS = Map.of(
            DevSeedData.VAULT_SHEET_1_ID, new VaultItemSummary(
                    DevSeedData.VAULT_SHEET_1_ID,
                    DevSeedData.CLASS_1_ID,
                    "SHEET",
                    "Sheet 3: Divide & Conquer",
                    "Algorithms",
                    Instant.now().plus(5, ChronoUnit.DAYS),
                    4,
                    VaultItemStatus.AVAILABLE
            ),
            DevSeedData.VAULT_LAB_2_ID, new VaultItemSummary(
                    DevSeedData.VAULT_LAB_2_ID,
                    DevSeedData.CLASS_1_ID,
                    "LAB",
                    "Lab 2: Priority Scheduling",
                    "Operating Systems",
                    Instant.now().plus(2, ChronoUnit.DAYS),
                    8,
                    VaultItemStatus.UPDATED
            ),
            DevSeedData.VAULT_REMOVED_ID, new VaultItemSummary(
                    DevSeedData.VAULT_REMOVED_ID,
                    DevSeedData.CLASS_1_ID,
                    "LECTURE",
                    "Old Lecture Slides",
                    "Algorithms",
                    null,
                    32,
                    VaultItemStatus.REMOVED
            ),
            DevSeedData.VAULT_CLASS2_ID, new VaultItemSummary(
                    DevSeedData.VAULT_CLASS2_ID,
                    DevSeedData.CLASS_2_ID,
                    "SHEET",
                    "ER Modeling Practice",
                    "Databases",
                    Instant.now().plus(7, ChronoUnit.DAYS),
                    3,
                    VaultItemStatus.AVAILABLE
            )
    );

    @Override
    public Optional<VaultItemSummary> findById(UUID itemId) {
        return Optional.ofNullable(ITEMS.get(itemId));
    }

    @Override
    public boolean belongsToClass(UUID itemId, UUID classId) {
        return findById(itemId)
                .map(item -> item.classId().equals(classId))
                .orElse(false);
    }
}