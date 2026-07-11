CREATE INDEX ix_tasks_status_created_at_id
    ON tasks (status, created_at DESC, id DESC);
