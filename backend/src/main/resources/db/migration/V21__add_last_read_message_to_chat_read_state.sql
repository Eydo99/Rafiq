-- Store the exact message at the user's read boundary. The existing timestamp
-- remains available as a fallback and lets us backfill existing read states.
ALTER TABLE chat_read_state
    ADD COLUMN last_read_message_id uuid;

-- Preserve existing read positions by selecting the latest message that had
-- already been created when the recorded read timestamp was written.
UPDATE chat_read_state read_state
SET last_read_message_id = (
    SELECT message.id
    FROM chat_messages message
    WHERE message.room_id = read_state.room_id
      AND message.created_at <= read_state.last_read_at
    ORDER BY message.created_at DESC, message.id DESC
    LIMIT 1
);

ALTER TABLE chat_read_state
    ADD CONSTRAINT fk_chat_read_state_last_read_message
        FOREIGN KEY (last_read_message_id)
        REFERENCES chat_messages (id)
        ON DELETE SET NULL;

CREATE INDEX idx_chat_read_state_last_read_message
    ON chat_read_state (last_read_message_id)
    WHERE last_read_message_id IS NOT NULL;
