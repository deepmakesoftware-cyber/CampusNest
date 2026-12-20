package com.campusnest.geocoding;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.campusnest.common.error.ApiException;

/**
 * B8: address search and "what is at this map point" for the listing form.
 * Adds what the free service needs from us: a cache (the same address is looked up once),
 * a per-person limit, and a friendly error when there is no internet.
 */
@Service
public class GeocodingService {

    static final int PER_USER_LIMIT = 30;
    static final Duration PER_USER_WINDOW = Duration.ofMinutes(10);
    private static final int CACHE_SIZE = 500;

    private final Geocoder geocoder;
    private final boolean enabled;
    private final Map<String, Object> cache = Collections.synchronizedMap(new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Object> eldest) {
            return size() > CACHE_SIZE;
        }
    });
    private final Map<Long, Deque<Instant>> recentByUser = new ConcurrentHashMap<>();

    public GeocodingService(Geocoder geocoder, @Value("${campusnest.geocoding.enabled}") boolean enabled) {
        this.geocoder = geocoder;
        this.enabled = enabled;
    }

    @SuppressWarnings("unchecked")
    public List<Place> search(Long userId, String query) {
        String q = query == null ? "" : query.trim().replaceAll("\\s+", " ");
        if (q.length() < 3 || q.length() > 200) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_PARAMETER", "Type at least 3 characters of the address.",
                    Map.of("q", "must be 3 to 200 characters"));
        }
        String key = "s:" + q.toLowerCase(Locale.ROOT);
        Object cached = cache.get(key);
        if (cached != null) {
            return (List<Place>) cached;
        }
        checkAvailable(userId);
        List<Place> places = List.copyOf(call(() -> geocoder.search(q)));
        cache.put(key, places);
        return places;
    }

    @SuppressWarnings("unchecked")
    public Optional<Place> reverse(Long userId, double latitude, double longitude) {
        if (latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180) {
            throw ApiException.badRequest("INVALID_PARAMETER", "That is not a valid map point.");
        }
        // About 1 m: clicking the same spot twice uses the cache.
        String key = String.format(Locale.ROOT, "r:%.5f,%.5f", latitude, longitude);
        Object cached = cache.get(key);
        if (cached != null) {
            return (Optional<Place>) cached;
        }
        checkAvailable(userId);
        Optional<Place> place = call(() -> geocoder.reverse(latitude, longitude));
        cache.put(key, place);
        return place;
    }

    private void checkAvailable(Long userId) {
        if (!enabled) {
            throw unavailable();
        }
        Instant now = Instant.now();
        Deque<Instant> recent = recentByUser.computeIfAbsent(userId, id -> new ArrayDeque<>());
        synchronized (recent) {
            while (!recent.isEmpty() && recent.peekFirst().isBefore(now.minus(PER_USER_WINDOW))) {
                recent.pollFirst();
            }
            if (recent.size() >= PER_USER_LIMIT) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "TOO_MANY_SEARCHES",
                        "That is a lot of address searches. Please wait a few minutes, or click the map instead.");
            }
            recent.addLast(now);
        }
    }

    private static <T> T call(java.util.function.Supplier<T> lookup) {
        try {
            return lookup.get();
        } catch (Geocoder.UnavailableException e) {
            throw unavailable();
        }
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "GEOCODING_UNAVAILABLE",
                "Address search is not available right now (it needs an internet connection). "
                        + "You can still click the map or type the coordinates.");
    }
}
