-- B16 failure recovery: a student can dismiss an alert ("Green Nest PG is now full"). The alert comes back if the
-- listing changes again after the dismissal.
CREATE TABLE recovery_dismissals (
    student_id    BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    listing_id    BIGINT      NOT NULL REFERENCES listings (id) ON DELETE CASCADE,
    dismissed_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (student_id, listing_id)
);
