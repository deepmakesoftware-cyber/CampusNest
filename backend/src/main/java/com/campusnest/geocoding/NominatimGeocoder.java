package com.campusnest.geocoding;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Address search with OpenStreetMap's free Nominatim service (B8).
 *
 * Its usage policy is followed: at most one request per second for the whole server, a real
 * User-Agent, results cached (GeocodingService), searches only when the user presses Search
 * (never while typing), and the attribution is shown next to the search box.
 * Data: (c) OpenStreetMap contributors, ODbL.
 */
@Component
public class NominatimGeocoder implements Geocoder {

    private static final ParameterizedTypeReference<List<Map<String, Object>>> LIST = new ParameterizedTypeReference<>() {
    };
    private static final ParameterizedTypeReference<Map<String, Object>> OBJECT = new ParameterizedTypeReference<>() {
    };
    private static final Pattern PIN = Pattern.compile("^[1-9][0-9]{5}$");
    // Mumbai Metropolitan Region, west,north,east,south: Mumbai, Thane, Navi Mumbai.
    private static final String VIEWBOX = "72.75,19.45,73.25,18.85";
    private static final long MIN_GAP_MILLIS = 1100;

    private final RestClient http;
    private long lastCallAt;

    public NominatimGeocoder(@Value("${campusnest.geocoding.base-url}") String baseUrl) {
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(8));
        this.http = RestClient.builder()
                .baseUrl(baseUrl)
                .requestFactory(factory)
                .defaultHeader("User-Agent", "CampusNest/1.0 (student accommodation project)")
                .defaultHeader("Accept-Language", "en")
                .build();
    }

    @Override
    public List<Place> search(String query) {
        waitForTurn();
        try {
            List<Map<String, Object>> rows = http.get()
                    .uri(b -> b.path("/search").queryParam("format", "jsonv2").queryParam("addressdetails", 1)
                            .queryParam("countrycodes", "in").queryParam("limit", 5)
                            .queryParam("viewbox", VIEWBOX).queryParam("bounded", 1).queryParam("q", query).build())
                    .retrieve().body(LIST);
            List<Place> places = new ArrayList<>();
            if (rows != null) {
                for (Map<String, Object> row : rows) {
                    toPlace(row).ifPresent(places::add);
                }
            }
            return places;
        } catch (RestClientException e) {
            throw new UnavailableException("Address search failed", e);
        }
    }

    @Override
    public Optional<Place> reverse(double latitude, double longitude) {
        waitForTurn();
        try {
            Map<String, Object> row = http.get()
                    .uri(b -> b.path("/reverse").queryParam("format", "jsonv2").queryParam("addressdetails", 1)
                            .queryParam("zoom", 18).queryParam("lat", latitude).queryParam("lon", longitude).build())
                    .retrieve().body(OBJECT);
            return row == null || row.containsKey("error") ? Optional.empty() : toPlace(row);
        } catch (RestClientException e) {
            throw new UnavailableException("Reverse lookup failed", e);
        }
    }

    /** One request per second for the whole server (Nominatim's limit). */
    private synchronized void waitForTurn() {
        long wait = lastCallAt + MIN_GAP_MILLIS - System.currentTimeMillis();
        if (wait > 0) {
            try {
                Thread.sleep(wait);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        lastCallAt = System.currentTimeMillis();
    }

    /** Maps one Nominatim result to a Place. Package-private for the unit test. */
    static Optional<Place> toPlace(Map<String, Object> row) {
        Double lat = number(row.get("lat"));
        Double lon = number(row.get("lon"));
        if (lat == null || lon == null) {
            return Optional.empty();
        }
        Map<?, ?> address = row.get("address") instanceof Map<?, ?> m ? m : Map.of();
        String houseNumber = text(address.get("house_number"));
        String road = text(address.get("road"));
        String name = text(row.get("name"));
        String line = join(houseNumber, road);
        if (name != null && (line == null || !line.contains(name))) {
            line = join(name, line);
        }
        String locality = first(address, "suburb", "neighbourhood", "quarter", "city_district", "town", "village", "city");
        String postcode = text(address.get("postcode"));
        String pincode = postcode != null && PIN.matcher(postcode.replace(" ", "")).matches() ? postcode.replace(" ", "") : null;
        String label = text(row.get("display_name"));
        if (label != null && label.length() > 200) {
            label = label.substring(0, 197) + "...";
        }
        return Optional.of(new Place(label, cap(line, 300), cap(locality, 100), pincode, round6(lat), round6(lon)));
    }

    private static String first(Map<?, ?> address, String... keys) {
        for (String key : keys) {
            String value = text(address.get(key));
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private static String join(String a, String b) {
        if (a == null) {
            return b;
        }
        return b == null ? a : a + ", " + b;
    }

    private static String text(Object value) {
        if (value == null) {
            return null;
        }
        String s = value.toString().trim();
        return s.isEmpty() ? null : s;
    }

    private static String cap(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }

    private static Double number(Object value) {
        try {
            return value == null ? null : Double.valueOf(value.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static double round6(double v) {
        return Math.round(v * 1e6) / 1e6;
    }
}
