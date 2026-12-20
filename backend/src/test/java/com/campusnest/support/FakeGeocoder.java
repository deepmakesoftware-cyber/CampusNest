package com.campusnest.support;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import com.campusnest.geocoding.Geocoder;
import com.campusnest.geocoding.Place;

/**
 * Predictable stand-in for Nominatim:
 * a query containing "offline" fails as if there were no internet, "nowhere" finds nothing,
 * anything else finds one place in Matunga. Reverse lookups at latitude 0 find nothing.
 */
public class FakeGeocoder implements Geocoder {

    public final AtomicInteger calls = new AtomicInteger();

    @Override
    public List<Place> search(String query) {
        calls.incrementAndGet();
        if (query.contains("offline")) {
            throw new UnavailableException("no network", null);
        }
        if (query.contains("nowhere")) {
            return List.of();
        }
        return List.of(new Place("Found: " + query + ", Matunga East, Mumbai", "12, Bhau Daji Road", "Matunga East",
                "400019", 19.0269, 72.8553));
    }

    @Override
    public Optional<Place> reverse(double latitude, double longitude) {
        calls.incrementAndGet();
        if (latitude == 0) {
            return Optional.empty();
        }
        return Optional.of(new Place("Near " + latitude + "," + longitude, "Lady Jamshetji Road", "Mahim West", "400016",
                latitude, longitude));
    }
}
