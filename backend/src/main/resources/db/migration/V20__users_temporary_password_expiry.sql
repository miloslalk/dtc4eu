-- V20 — temporary passwords expire (security audit, 9 Dec 2026).
-- An admin-issued temporary password (must_change_password) used to stay valid
-- until changed, so an account nobody signed into kept it for good. It now
-- expires (app.security.temporary-password-ttl, default 14 days); the login and
-- refresh endpoints refuse it after that and an admin issues a new one. NULL =
-- no expiry: permanent passwords, and the seed admin's start-up rotation
-- (SeedAdminRotation), which must not lock the only admin out of production.
ALTER TABLE users ADD COLUMN temporary_password_expires_at TIMESTAMPTZ;

-- Temporary passwords already handed out get the default grace from this deploy.
UPDATE users SET temporary_password_expires_at = now() + INTERVAL '14 days'
 WHERE must_change_password AND username <> 'admin';
