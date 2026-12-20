CREATE TABLE recovery_plans (
    user_id BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    deadline DATE NOT NULL,
    stay_days INTEGER NOT NULL CHECK (stay_days BETWEEN 15 AND 30),
    stage VARCHAR(16) NOT NULL CHECK (stage IN ('SEARCHING', 'CONTACTED', 'ARRANGED', 'MOVED'))
);

-- Null means unknown, zero explicitly rules out short stays.
ALTER TABLE listings ADD COLUMN minimum_stay_days INTEGER
    CHECK (minimum_stay_days = 0 OR minimum_stay_days BETWEEN 15 AND 30);
UPDATE listings SET minimum_stay_days = 15 WHERE is_sample_data AND property_type = 'PG';

ALTER TABLE roommate_profiles
    ADD COLUMN interim BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN temperature INTEGER CHECK (temperature BETWEEN 16 AND 32),
    ADD COLUMN noise_tolerance INTEGER CHECK (noise_tolerance BETWEEN 1 AND 5),
    ADD COLUMN bill_habit INTEGER CHECK (bill_habit BETWEEN 1 AND 3);

-- Only server-defined rule keys are editable, never signed text.
CREATE TABLE agreement_rules (
    request_id BIGINT REFERENCES roommate_requests(id) ON DELETE CASCADE,
    group_id BIGINT REFERENCES roommate_groups(id) ON DELETE CASCADE,
    rule_key VARCHAR(20) NOT NULL,
    CHECK (num_nonnulls(request_id, group_id) = 1),
    UNIQUE NULLS NOT DISTINCT (request_id, group_id, rule_key)
);
