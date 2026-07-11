REVOKE CREATE ON SCHEMA public FROM PUBLIC;
GRANT USAGE ON SCHEMA public TO task_manager_app;

REVOKE ALL PRIVILEGES
    ON ALL TABLES IN SCHEMA public
    FROM task_manager_app;

GRANT SELECT
    ON TABLE app_users
    TO task_manager_app;

GRANT SELECT, INSERT, UPDATE, DELETE
    ON TABLE tasks, refresh_tokens
    TO task_manager_app;
