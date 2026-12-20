-- B2 (change password) and B3 (reset password): when the password last changed.
-- Any session that logged in before this moment is ended (see ActiveAccountFilter),
-- so changing a password signs the account out everywhere else.
ALTER TABLE users ADD COLUMN credentials_changed_at TIMESTAMPTZ;
