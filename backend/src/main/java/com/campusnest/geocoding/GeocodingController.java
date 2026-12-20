package com.campusnest.geocoding;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.campusnest.auth.AppUserPrincipal;

/** B8: address search for the listing form. Any logged-in user; results are public map data. */
@RestController
public class GeocodingController {

    private final GeocodingService geocoding;

    public GeocodingController(GeocodingService geocoding) {
        this.geocoding = geocoding;
    }

    @GetMapping("/api/v1/geo/search")
    public List<Place> search(@AuthenticationPrincipal AppUserPrincipal me, @RequestParam String q) {
        return geocoding.search(me.getId(), q);
    }

    /** 204 when the map data has no address for that point. */
    @GetMapping("/api/v1/geo/reverse")
    public ResponseEntity<Place> reverse(@AuthenticationPrincipal AppUserPrincipal me, @RequestParam double lat,
            @RequestParam double lng) {
        return geocoding.reverse(me.getId(), lat, lng).map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }
}
