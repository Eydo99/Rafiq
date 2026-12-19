create table user_totp_factor (
                                  user_id uuid primary key references app_user(id) on delete cascade,
                                  secret_ciphertext bytea not null,
                                  status varchar(16) not null
                                      check (status in ('PENDING', 'ACTIVE')),
                                  created_at timestamptz not null default current_timestamp,
                                  pending_expires_at timestamptz,
                                  activated_at timestamptz,
                                  constraint valid_totp_factor_state check (
                                      (status = 'PENDING'
                                          and pending_expires_at is not null
                                          and activated_at is null)
                                          or
                                      (status = 'ACTIVE'
                                          and pending_expires_at is null
                                          and activated_at is not null)
                                      )
);
