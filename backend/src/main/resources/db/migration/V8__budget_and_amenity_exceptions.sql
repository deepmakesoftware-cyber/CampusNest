ALTER TABLE listings ADD COLUMN amenity_exceptions VARCHAR(300);

-- Keep the existing combined ceiling for scoring. Older budgets have no known split.
ALTER TABLE student_preferences ADD COLUMN monthly_bills INTEGER,
    ADD CONSTRAINT ck_monthly_bills CHECK (monthly_bills >= 0 AND monthly_bills < budget_max);
