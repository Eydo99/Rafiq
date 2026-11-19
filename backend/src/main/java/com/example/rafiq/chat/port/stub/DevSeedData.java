package com.example.rafiq.chat.port.stub;

import java.util.UUID;

/**
 * Fixed UUIDs for the local dev profile so stubs stay consistent across requests.
 */
public final class DevSeedData {

    private DevSeedData() {}

    // 2 Classes
    public static final UUID CLASS_1_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    public static final UUID CLASS_2_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    // Users
    public static final UUID LEADER_ID    = UUID.fromString("aaaa0001-0000-0000-0000-000000000001");
    public static final UUID MODERATOR_ID = UUID.fromString("aaaa0002-0000-0000-0000-000000000002");
    public static final UUID MEMBER_1_ID  = UUID.fromString("aaaa0003-0000-0000-0000-000000000003");
    public static final UUID MEMBER_2_ID  = UUID.fromString("aaaa0004-0000-0000-0000-000000000004");
    public static final UUID OUTSIDER_ID  = UUID.fromString("aaaa0005-0000-0000-0000-000000000005");

    // Subjects (Class 1)
    public static final UUID SUBJECT_ALGO_ID = UUID.fromString("bbbb0001-0000-0000-0000-000000000001");
    public static final UUID SUBJECT_OS_ID   = UUID.fromString("bbbb0002-0000-0000-0000-000000000002");

    // Subjects (Class 2)
    public static final UUID SUBJECT_DB_ID   = UUID.fromString("bbbb0003-0000-0000-0000-000000000003");

    // Vault Items
    public static final UUID VAULT_SHEET_1_ID   = UUID.fromString("cccc0001-0000-0000-0000-000000000001");
    public static final UUID VAULT_LAB_2_ID     = UUID.fromString("cccc0002-0000-0000-0000-000000000002");
    public static final UUID VAULT_REMOVED_ID   = UUID.fromString("cccc0003-0000-0000-0000-000000000003");
    public static final UUID VAULT_CLASS2_ID    = UUID.fromString("cccc0004-0000-0000-0000-000000000004");
}