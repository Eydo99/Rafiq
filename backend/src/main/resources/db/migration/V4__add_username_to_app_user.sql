ALTER TABLE app_user
    ADD COLUMN username varchar(30) COLLATE "C" NOT NULL;

ALTER TABLE app_user
    ADD CONSTRAINT unique_user_username UNIQUE (username);
