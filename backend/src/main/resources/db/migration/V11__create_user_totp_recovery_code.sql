CREATE TABLE user_totp_recovery_code (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL
        REFERENCES user_totp_factor(user_id)
        ON DELETE CASCADE,
    code_hash BYTEA NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    used_at TIMESTAMPTZ,
    CONSTRAINT unique_user_totp_recovery_code_hash
        UNIQUE (user_id, code_hash)
);


/*
 partial index: PostgreSQL includes only rows where used_at IS NULL.
 Once a code is used and used_at is set, its row no longer needs to be in this index.
 That keeps the index smaller than one covering every recovery code.
 */
CREATE INDEX idx_user_totp_recovery_code_user_unused
    ON user_totp_recovery_code (user_id)
    WHERE used_at IS NULL;
