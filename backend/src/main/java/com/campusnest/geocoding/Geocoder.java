package com.campusnest.geocoding;

import java.util.List;
import java.util.Optional;

/** Turns addresses into map points and back. The real one is NominatimGeocoder; tests use a fake. */
public interface Geocoder {

    /** Up to 5 matches in the Mumbai region, best first. */
    List<Place> search(String query);

    /** The address at (or nearest to) a map point, if the map data has one. */
    Optional<Place> reverse(double latitude, double longitude);

    /** Thrown when the service cannot be reached (no internet, timeout, service error). */
    class UnavailableException extends RuntimeException {
        public UnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
