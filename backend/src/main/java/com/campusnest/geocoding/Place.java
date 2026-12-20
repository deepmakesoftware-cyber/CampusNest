package com.campusnest.geocoding;

/**
 * A place found by address search or by reverse lookup of a map point.
 * Any text field may be null when the map data does not have it.
 */
public record Place(String label, String addressLine, String locality, String pincode, double latitude,
        double longitude) {
}
