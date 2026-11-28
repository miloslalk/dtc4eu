-- V6 — security review: the private bootstrap password that replaces the
-- published seed (SEED_ADMIN_PASSWORD) must be changed at first sign-in. Until
-- then the CMS only lets the user read itself and change its own password.
ALTER TABLE admin_users ADD COLUMN must_change_password BOOLEAN NOT NULL DEFAULT FALSE;
