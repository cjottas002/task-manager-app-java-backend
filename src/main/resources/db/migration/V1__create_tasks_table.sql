CREATE TABLE tasks
(
    id          UUID                     PRIMARY KEY,
    title       VARCHAR(150)             NOT NULL,
    description VARCHAR(2000)            NOT NULL DEFAULT '',
    status      VARCHAR(32)              NOT NULL,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version     BIGINT                   NOT NULL DEFAULT 0,
    CONSTRAINT ck_tasks_status CHECK (status IN ('PENDING', 'COMPLETED'))
);

CREATE INDEX ix_tasks_created_at ON tasks (created_at DESC);
