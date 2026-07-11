CREATE TABLE app_users
(
    id            UUID                     PRIMARY KEY,
    username      VARCHAR(100)             NOT NULL,
    password_hash VARCHAR(255)             NOT NULL,
    role          VARCHAR(16)              NOT NULL,
    enabled       BOOLEAN                  NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version       BIGINT                   NOT NULL DEFAULT 0,
    CONSTRAINT ck_app_users_username_normalized
        CHECK (username = LOWER(TRIM(username)) AND CHAR_LENGTH(username) > 0),
    CONSTRAINT ck_app_users_role CHECK (role IN ('USER', 'ADMIN'))
);

CREATE UNIQUE INDEX ux_app_users_username ON app_users (username);

INSERT INTO app_users
    (id, username, password_hash, role, enabled, created_at, updated_at, version)
VALUES
    (CAST('00000000-0000-0000-0000-000000000001' AS UUID),
     'demo',
     '!',
     'USER',
     FALSE,
     CURRENT_TIMESTAMP,
     CURRENT_TIMESTAMP,
     0);

CREATE TABLE refresh_tokens
(
    id         UUID                     PRIMARY KEY,
    user_id    UUID                     NOT NULL,
    token_hash VARCHAR(64)              NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    revoked_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uq_refresh_tokens_token_hash UNIQUE (token_hash),
    CONSTRAINT ck_refresh_tokens_hash_length CHECK (CHAR_LENGTH(token_hash) = 64),
    CONSTRAINT ck_refresh_tokens_expiration CHECK (expires_at > created_at),
    CONSTRAINT ck_refresh_tokens_revocation CHECK (revoked_at IS NULL OR revoked_at >= created_at),
    CONSTRAINT fk_refresh_tokens_user
        FOREIGN KEY (user_id) REFERENCES app_users (id) ON DELETE CASCADE
);

CREATE INDEX ix_refresh_tokens_user_active
    ON refresh_tokens (user_id, revoked_at, expires_at);

CREATE INDEX ix_refresh_tokens_expires_at
    ON refresh_tokens (expires_at);

ALTER TABLE tasks ADD COLUMN owner_id UUID;

UPDATE tasks
SET owner_id = CAST('00000000-0000-0000-0000-000000000001' AS UUID)
WHERE owner_id IS NULL;

ALTER TABLE tasks ALTER COLUMN owner_id SET NOT NULL;

ALTER TABLE tasks
    ADD CONSTRAINT fk_tasks_owner
        FOREIGN KEY (owner_id) REFERENCES app_users (id) ON DELETE RESTRICT;

CREATE INDEX ix_tasks_owner_status_created_at_id
    ON tasks (owner_id, status, created_at DESC, id DESC);

CREATE INDEX ix_tasks_owner_created_at_id
    ON tasks (owner_id, created_at DESC, id DESC);
