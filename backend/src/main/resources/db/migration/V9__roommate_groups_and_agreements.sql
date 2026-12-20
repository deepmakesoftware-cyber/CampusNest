ALTER TABLE roommate_profiles ADD COLUMN pets_allowed BOOLEAN;

CREATE TABLE roommate_groups (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    creator_id BIGINT NOT NULL REFERENCES users(id),
    name VARCHAR(60) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE group_members (
    group_id BIGINT REFERENCES roommate_groups(id) ON DELETE CASCADE,
    user_id BIGINT REFERENCES roommate_profiles(user_id),
    confirmed BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (group_id, user_id)
);

CREATE TABLE group_applications (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    group_id BIGINT NOT NULL REFERENCES roommate_groups(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES roommate_profiles(user_id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    status VARCHAR(12) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','ACCEPTED','CLOSED'))
);
CREATE UNIQUE INDEX one_group_application ON group_applications(group_id, user_id) WHERE status <> 'CLOSED';
CREATE UNIQUE INDEX one_group_match ON group_applications(group_id) WHERE status = 'ACCEPTED';

CREATE TABLE group_approvals (
    application_id BIGINT REFERENCES group_applications(id) ON DELETE CASCADE,
    user_id BIGINT REFERENCES users(id),
    PRIMARY KEY (application_id, user_id)
);

-- Store the exact text on the first signature. A match has one immutable document.
CREATE TABLE roommate_agreements (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    request_id BIGINT UNIQUE REFERENCES roommate_requests(id),
    group_id BIGINT UNIQUE REFERENCES roommate_groups(id),
    clauses TEXT NOT NULL,
    CHECK (num_nonnulls(request_id, group_id) = 1)
);
CREATE TABLE agreement_signatures (
    agreement_id BIGINT REFERENCES roommate_agreements(id),
    user_id BIGINT REFERENCES users(id),
    signature VARCHAR(60) NOT NULL,
    signed_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (agreement_id, user_id)
);
