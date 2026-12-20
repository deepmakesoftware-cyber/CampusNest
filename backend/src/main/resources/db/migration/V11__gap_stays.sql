-- B15 gap-stay planner.
-- A full room type can say when its next bed is expected to be free ("khaali hone wala hai").
ALTER TABLE room_options ADD COLUMN next_free_on DATE;

-- A listing can offer short stays (a few nights or weeks) at a nightly rate, for students waiting for another place.
-- Both NULL = no short stays.
ALTER TABLE listings
    ADD COLUMN short_stay_nightly_rate INTEGER,
    ADD COLUMN short_stay_min_nights INTEGER,
    ADD CONSTRAINT ck_listings_short_stay_rate CHECK (short_stay_nightly_rate IS NULL OR short_stay_nightly_rate BETWEEN 100 AND 20000),
    ADD CONSTRAINT ck_listings_short_stay_min CHECK (short_stay_min_nights IS NULL OR short_stay_min_nights BETWEEN 1 AND 60),
    ADD CONSTRAINT ck_listings_short_stay_pair CHECK ((short_stay_nightly_rate IS NULL) = (short_stay_min_nights IS NULL));
