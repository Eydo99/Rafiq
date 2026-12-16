-- Stores signup details and the current email verification challenge until the user verifies their email and Rafiq creates the account.
CREATE TABLE pending_signup (
                                id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                original_email VARCHAR(254) NOT NULL,
                                canonical_email VARCHAR(254) NOT NULL,
                                username VARCHAR(30) NOT NULL,
                                password_hash VARCHAR(255) NOT NULL,
                                otp_verifier BYTEA NOT NULL,
                                otp_expires_at TIMESTAMPTZ NOT NULL,
                                failed_attempts INTEGER NOT NULL DEFAULT 0,
                                created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

                                CONSTRAINT unique_pending_signup_email UNIQUE (canonical_email),
                                CONSTRAINT check_pending_signup_failed_attempts
                                    CHECK (failed_attempts BETWEEN 0 AND 5)
);

-- Records initial OTP sends and resends by canonical email.
-- Keeps the send history across signup restarts so Rafiq can enforce the one-minute cooldown and rolling hourly resend limit.
CREATE TABLE signup_otp_send (
                                 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
                                 canonical_email VARCHAR(254) NOT NULL,
                                 sent_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                                 is_resend BOOLEAN NOT NULL
);


CREATE INDEX idx_signup_otp_send_email_time
    ON signup_otp_send (canonical_email, sent_at DESC);
