CREATE TABLE chat_rooms (
                            id          uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
                            class_id    uuid        NOT NULL,
                            subject_id  uuid,
                            room_type   varchar(20) NOT NULL,
                            is_locked   boolean     NOT NULL DEFAULT false,
                            created_at  timestamptz NOT NULL DEFAULT now(),
                            CONSTRAINT chk_chat_rooms_type
                                CHECK (room_type IN ('GENERAL', 'SUBJECT', 'ANNOUNCEMENTS')),
                            CONSTRAINT chk_chat_rooms_subject
                                CHECK ((room_type = 'SUBJECT' AND subject_id IS NOT NULL)
                                    OR (room_type <> 'SUBJECT' AND subject_id IS NULL))
);

CREATE INDEX idx_chat_rooms_class ON chat_rooms (class_id);

CREATE UNIQUE INDEX uq_chat_rooms_general
    ON chat_rooms (class_id) WHERE room_type = 'GENERAL';
CREATE UNIQUE INDEX uq_chat_rooms_announcements
    ON chat_rooms (class_id) WHERE room_type = 'ANNOUNCEMENTS';
CREATE UNIQUE INDEX uq_chat_rooms_subject
    ON chat_rooms (class_id, subject_id) WHERE room_type = 'SUBJECT';


CREATE TABLE chat_messages (
                               id                uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
                               room_id           uuid        NOT NULL REFERENCES chat_rooms (id),
                               user_id           uuid        NOT NULL,
                               kind              varchar(20) NOT NULL DEFAULT 'TEXT',
                               body              text        NOT NULL DEFAULT '',
                               reply_to_id       uuid        REFERENCES chat_messages (id),
                               attached_item_id  uuid,
                               class_item_id     uuid,
                               status            varchar(30) NOT NULL DEFAULT 'VISIBLE',
                               pinned_at         timestamptz,
                               pinned_by         uuid,
                               created_at        timestamptz NOT NULL DEFAULT now(),
                               CONSTRAINT chk_chat_messages_kind
                                   CHECK (kind IN ('TEXT', 'ANNOUNCEMENT', 'SYSTEM')),
                               CONSTRAINT chk_chat_messages_status
                                   CHECK (status IN ('VISIBLE', 'DELETED_BY_AUTHOR', 'REMOVED_BY_MODERATOR')),
                               CONSTRAINT chk_chat_messages_body
                                   CHECK (char_length(body) <= 2000
                                       AND (char_length(body) > 0 OR attached_item_id IS NOT NULL))
);


CREATE INDEX idx_chat_messages_room_created
    ON chat_messages (room_id, created_at DESC, id DESC);

CREATE INDEX idx_chat_messages_reply_to
    ON chat_messages (reply_to_id) WHERE reply_to_id IS NOT NULL;

CREATE INDEX idx_chat_messages_pinned
    ON chat_messages (room_id, pinned_at DESC) WHERE pinned_at IS NOT NULL;

CREATE TABLE chat_read_state (
                                 room_id       uuid        NOT NULL REFERENCES chat_rooms (id) ON DELETE CASCADE,
                                 user_id       uuid        NOT NULL,
                                 last_read_at  timestamptz NOT NULL DEFAULT now(),
                                 is_muted      boolean     NOT NULL DEFAULT false,
                                 PRIMARY KEY (room_id, user_id)
);

CREATE TABLE chat_reports (
                              id           uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
                              message_id   uuid        NOT NULL REFERENCES chat_messages (id),
                              reporter_id  uuid        NOT NULL,
                              reason       varchar(30) NOT NULL,
                              note         text,
                              status       varchar(20) NOT NULL DEFAULT 'OPEN',
                              reviewed_by  uuid,
                              reviewed_at  timestamptz,
                              created_at   timestamptz NOT NULL DEFAULT now(),
                              CONSTRAINT chk_chat_reports_reason
                                  CHECK (reason IN ('GRADED_SOLUTION', 'EXAM_LEAK', 'ABUSE',
                                                    'SPAM', 'PIRATED_FILE', 'OTHER')),
                              CONSTRAINT chk_chat_reports_status
                                  CHECK (status IN ('OPEN', 'ACTIONED', 'DISMISSED')),
                              CONSTRAINT uq_chat_reports_once UNIQUE (message_id, reporter_id)
);

CREATE INDEX idx_chat_reports_open ON chat_reports (status, created_at DESC);

CREATE TABLE chat_mutes (
                            id          uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
                            class_id    uuid        NOT NULL,
                            user_id     uuid        NOT NULL,
                            muted_by    uuid        NOT NULL,
                            reason      text,
                            expires_at  timestamptz,            -- null = until unmuted
                            lifted_at   timestamptz,            -- set when unmuted early
                            created_at  timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX idx_chat_mutes_lookup ON chat_mutes (class_id, user_id);


CREATE TABLE chat_moderation_log (
                                     id              uuid        PRIMARY KEY DEFAULT gen_random_uuid(),
                                     class_id        uuid        NOT NULL,
                                     room_id         uuid        REFERENCES chat_rooms (id),
                                     message_id      uuid        REFERENCES chat_messages (id),
                                     actor_id        uuid        NOT NULL,
                                     target_user_id  uuid,
                                     action          varchar(30) NOT NULL,
                                     reason          text,
                                     created_at      timestamptz NOT NULL DEFAULT now(),
                                     CONSTRAINT chk_chat_moderation_action
                                         CHECK (action IN ('DELETE_MESSAGE', 'MUTE_USER', 'UNMUTE_USER',
                                             'LOCK_ROOM', 'UNLOCK_ROOM',
                                             'PIN_MESSAGE', 'UNPIN_MESSAGE', 'REVIEW_REPORT'))
    );

CREATE INDEX idx_chat_moderation_log_class
    ON chat_moderation_log (class_id, created_at DESC);
