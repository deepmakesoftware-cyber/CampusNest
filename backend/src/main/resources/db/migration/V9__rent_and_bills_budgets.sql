-- Students can budget rent and bills (electricity, food, maintenance, Wi-Fi, water, other) separately.
-- When both are set, budget_max holds their sum, so the overall budget rule stays the same.
-- Both NULL = the older single total budget.
ALTER TABLE student_preferences
    ADD COLUMN rent_budget INTEGER,
    ADD COLUMN bills_budget INTEGER,
    ADD CONSTRAINT ck_prefs_rent_budget CHECK (rent_budget BETWEEN 1000 AND 200000),
    ADD CONSTRAINT ck_prefs_bills_budget CHECK (bills_budget BETWEEN 0 AND 100000),
    ADD CONSTRAINT ck_prefs_budget_split CHECK ((rent_budget IS NULL) = (bills_budget IS NULL));
