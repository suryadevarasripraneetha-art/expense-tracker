-- One-time local database setup. Run through db/setup-db.ps1
-- (it passes the app password from .env; you type the postgres password).
-- Safe to re-run: it only creates what is missing.

\set ON_ERROR_STOP on
\getenv app_password DB_PASSWORD

-- Dedicated login role for the app (never let apps use the "postgres" superuser).
SELECT 'CREATE ROLE expense_app LOGIN'
WHERE NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'expense_app') \gexec

-- Keep the role's password in sync with .env.
SELECT format('ALTER ROLE expense_app WITH LOGIN PASSWORD %L', :'app_password') \gexec

-- Main database and a separate one for automated tests, both owned by the app role.
SELECT 'CREATE DATABASE expense_tracker OWNER expense_app'
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = 'expense_tracker') \gexec

SELECT 'CREATE DATABASE expense_tracker_test OWNER expense_app'
WHERE NOT EXISTS (SELECT 1 FROM pg_database WHERE datname = 'expense_tracker_test') \gexec

-- If a database already existed (e.g. created by an installer), make sure the
-- app role owns it, otherwise it can't create tables in the "public" schema.
ALTER DATABASE expense_tracker OWNER TO expense_app;
ALTER DATABASE expense_tracker_test OWNER TO expense_app;

SELECT datname AS database, pg_get_userbyid(datdba) AS owner
FROM pg_database WHERE datname LIKE 'expense_tracker%' ORDER BY datname;
