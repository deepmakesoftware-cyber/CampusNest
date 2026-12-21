-- V20 (B1): the Google account linked to a CampusNest account ("sub" claim: Google's stable user id).
ALTER TABLE users ADD COLUMN google_subject VARCHAR(255);
ALTER TABLE users ADD CONSTRAINT uq_users_google_subject UNIQUE (google_subject);
