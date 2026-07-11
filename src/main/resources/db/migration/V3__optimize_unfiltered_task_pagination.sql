DROP INDEX IF EXISTS ix_tasks_created_at;

CREATE INDEX ix_tasks_created_at_id
    ON tasks (created_at DESC, id DESC);
