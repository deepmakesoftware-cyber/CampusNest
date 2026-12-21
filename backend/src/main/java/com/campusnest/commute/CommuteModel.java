package com.campusnest.commute;

/**
 * How CampusNest ESTIMATES travel time for each mode (Phase 6). Every number below is a documented assumption
 * (docs/ALGORITHMS.md, section 4), not measured data, and every result is labelled approximate.
 *
 * - WALK, AUTO_RICKSHAW: road distance = straight line × 1.3 (see ApproximateCommute).
 * - BUS: same road distance at 13 km/h average plus 10 minutes waiting. Assumes a direct BEST route exists,
 *   which CampusNest cannot check (no route data), so the UI tells the student to confirm the route.
 * - LOCAL_TRAIN: see RailNetwork (B9): a route through the suburban lines, with changes.
 */
public final class CommuteModel {

    static final double BUS_KMH = 13.0;
    static final int BUS_WAIT_MINUTES = 10;
    static final int MAX_PRACTICAL_WALK_MINUTES = 30;

    private CommuteModel() {
    }

    static int walkMinutes(double straightKm) {
        return (int) Math.ceil(straightKm * ApproximateCommute.DETOUR_FACTOR / ApproximateCommute.WALK_KMH * 60);
    }

    static int busMinutes(double roadKm) {
        return (int) Math.ceil(roadKm / BUS_KMH * 60) + BUS_WAIT_MINUTES;
    }
}
