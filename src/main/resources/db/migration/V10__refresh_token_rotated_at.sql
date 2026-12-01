-- V10: remember WHEN a refresh token was replaced by rotation (as opposed to revoked by logout).
-- A token rotated a few seconds ago may be presented again by a parallel request or a second
-- browser tab; within a short grace period that's treated as normal, not as theft.
ALTER TABLE refresh_tokens ADD COLUMN rotated_at TIMESTAMPTZ;
