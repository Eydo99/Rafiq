ALTER TABLE pending_signup
    ADD COLUMN google_subject VARCHAR(255),
    ADD COLUMN google_claim_expires_at TIMESTAMPTZ,
    ADD CONSTRAINT check_pending_signup_google_claim
        CHECK ((google_subject IS NULL) = (google_claim_expires_at IS NULL));
