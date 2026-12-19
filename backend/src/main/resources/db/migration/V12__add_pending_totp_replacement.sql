ALTER TABLE user_totp_factor
    ADD COLUMN replacement_secret_ciphertext BYTEA,
    ADD COLUMN replacement_expires_at TIMESTAMPTZ,
    ADD CONSTRAINT valid_totp_replacement_state CHECK (
        (replacement_secret_ciphertext IS NULL
            AND replacement_expires_at IS NULL)
            OR
        (status = 'ACTIVE'
            AND replacement_secret_ciphertext IS NOT NULL
            AND replacement_expires_at IS NOT NULL)
        );
