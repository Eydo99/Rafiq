ALTER TABLE chat_messages
    ADD COLUMN deleted_at timestamptz,
    ADD COLUMN deleted_by uuid;

ALTER TABLE chat_moderation_log
DROP CONSTRAINT chk_chat_moderation_action,
    ADD CONSTRAINT chk_chat_moderation_action
        CHECK (action IN (
            'DELETE_MESSAGE',
            'RESTORE_MESSAGE',
            'MUTE_USER',
            'UNMUTE_USER',
            'LOCK_ROOM',
            'UNLOCK_ROOM',
            'PIN_MESSAGE',
            'UNPIN_MESSAGE',
            'REVIEW_REPORT'
        ));
