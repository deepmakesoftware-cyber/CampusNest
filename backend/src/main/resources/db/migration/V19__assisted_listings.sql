-- V19 (B7): listings that CampusNest staff prepare for an owner (e.g. during a phone call).
-- Staff may prepare and edit the draft; only the owner can submit it for review (that is the owner's consent).
ALTER TABLE listings ADD COLUMN assisted_by BIGINT REFERENCES users (id) ON DELETE SET NULL;
ALTER TABLE listings ADD COLUMN assisted_at TIMESTAMPTZ;
-- What the staff member recorded about the owner's agreement, e.g. "Agreed by phone on 21 Dec, 4 pm".
ALTER TABLE listings ADD COLUMN assisted_consent_note VARCHAR(300);
