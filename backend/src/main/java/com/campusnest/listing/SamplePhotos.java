package com.campusnest.listing;

import java.util.List;
import java.util.Map;

import com.campusnest.listing.ListingDtos.ImageView;

/** Display-only replacements for the original demo PNGs. No user file or database row is rewritten. */
final class SamplePhotos {
    private SamplePhotos() {}

    private static final String ROOT = ListingViewMapper.IMAGE_URL_PREFIX + "samples/";
    private record Album(String cover, int height, String extra) {}

    // Curated 1120px-wide images. See docs/SAMPLE-PHOTOS.md for sources.
    private static final Map<String, Album> ALBUMS = Map.ofEntries(
            Map.entry("Green Nest PG", new Album("single-room", 747, "wardrobe")),
            Map.entry("Kings Circle Girls Hostel", new Album("photo-1709805619372-40de3f158e83", 726, "notebook")),
            Map.entry("Dadar TT Shared Flat", new Album("living-room", 747, "hob")),
            Map.entry("Wadala Budget Rooms", new Album("bedroom-window", 840, "utensils")),
            Map.entry("Sion Student Residency", new Album("city-view", 746, "study-window")),
            Map.entry("Parel Comfort PG", new Album("wardrobe", 747, "kitchen-oven")),
            Map.entry("Chembur Homestay for Women", new Album("tiled-bedroom", 747, "counter")),
            Map.entry("Kurla West Hostel", new Album("study-window", 1680, "photo-1709805619372-40de3f158e83")),
            Map.entry("Ghatkopar East PG", new Album("sitting-area", 1491, "single-room")),
            Map.entry("Mahim Causeway Rooms", new Album("window-seat", 747, "city-buildings")),
            Map.entry("Andheri East Co-living", new Album("andheri-kitchen", 630, "window-seat")),
            Map.entry("Thane Budget PG", new Album("grey-bedroom", 747, "hob")));

    static ImageView view(ListingImage image) {
        Listing listing = image.getListing();
        if (listing.isSampleData() && image.getWidth() == 800 && image.getHeight() == 600
                && "image/png".equals(image.getContentType()) && listing.isSeedPhoto(image)) {
            Album album = ALBUMS.get(listing.getTitle());
            if (album != null) {
                return new ImageView(image.getId(), ROOT + album.cover + ".jpg", 1120, album.height,
                        List.of(ROOT + album.extra + ".jpg"));
            }
        }
        return new ImageView(image.getId(), ListingViewMapper.IMAGE_URL_PREFIX + image.getId(),
                image.getWidth(), image.getHeight(), List.of());
    }
}
