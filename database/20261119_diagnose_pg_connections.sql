-- READ-ONLY diagnostics. Run as a PostgreSQL administrator on the SAME
-- PostgreSQL server hosting ems_db and ems_auth_db.
-- If the server has no free slots, use a reserved administrative connection.
-- No connections are terminated by this file.

SELECT current_database() AS connected_database,
       current_setting('max_connections')::int AS max_connections,
       current_setting('superuser_reserved_connections')::int AS reserved_superuser_slots,
       (SELECT count(*) FROM pg_stat_activity) AS all_current_sessions;

SELECT datname, usename, application_name, state,
       count(*) AS sessions
FROM pg_stat_activity
GROUP BY datname, usename, application_name, state
ORDER BY sessions DESC, datname, application_name;

SELECT pid, datname, usename, application_name, client_addr,
       state, backend_start,
       now() - backend_start AS session_age,
       CASE WHEN state = 'idle in transaction'
            THEN now() - xact_start END AS idle_transaction_age,
       wait_event_type, wait_event
FROM pg_stat_activity
WHERE datname IN ('ems_db', 'ems_auth_db')
ORDER BY backend_start NULLS LAST;

-- For an individual, confirmed stale EMS backend, a database administrator
-- may manually terminate exactly that PID after verifying it is safe.
-- Replace NNNNN with the verified PID; never run against all sessions:
-- SELECT pg_terminate_backend(NNNNN);
