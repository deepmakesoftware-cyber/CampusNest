package com.campusnest.geocoding;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;

import org.junit.jupiter.api.Test;

/** How one Nominatim answer becomes the address fields of the listing form. */
class NominatimGeocoderTest {

    @Test
    void buildsAddressLocalityAndPinFromTheAddressDetails() {
        Place p = NominatimGeocoder.toPlace(Map.of(
                "lat", "19.0222", "lon", "72.8561",
                "display_name", "VJTI, H R Mahajani Road, Matunga East, Mumbai, Maharashtra, 400019, India",
                "name", "VJTI",
                "address", Map.of("road", "H R Mahajani Road", "suburb", "Matunga East", "city", "Mumbai",
                        "postcode", "400019"))).orElseThrow();
        assertThat(p.addressLine()).isEqualTo("VJTI, H R Mahajani Road");
        assertThat(p.locality()).isEqualTo("Matunga East");
        assertThat(p.pincode()).isEqualTo("400019");
        assertThat(p.latitude()).isEqualTo(19.0222);
    }

    @Test
    void fallsBackThroughLocalityNamesAndDropsAnInvalidPin() {
        Place p = NominatimGeocoder.toPlace(Map.of(
                "lat", "19.07", "lon", "72.88",
                "address", Map.of("house_number", "7", "road", "LBS Marg", "neighbourhood", "Kurla West",
                        "postcode", "4000"))).orElseThrow();
        assertThat(p.addressLine()).isEqualTo("7, LBS Marg");
        assertThat(p.locality()).isEqualTo("Kurla West");
        assertThat(p.pincode()).isNull();
    }

    @Test
    void aResultWithoutCoordinatesIsSkipped() {
        assertThat(NominatimGeocoder.toPlace(Map.of("display_name", "Somewhere"))).isEmpty();
    }
}
