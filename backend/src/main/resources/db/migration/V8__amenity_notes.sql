-- An owner can add a short condition to any amenity answer, e.g. "Hot water 6–9 am only" or
-- "Wi-Fi in the common area only". NULL means no condition.
ALTER TABLE listing_amenities ADD COLUMN note VARCHAR(120);
