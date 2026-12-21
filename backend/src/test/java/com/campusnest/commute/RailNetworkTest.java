package com.campusnest.commute;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.campusnest.commute.RailNetwork.Interchange;
import com.campusnest.commute.RailNetwork.Journey;
import com.campusnest.commute.RailNetwork.Line;
import com.campusnest.commute.RailNetwork.Settings;
import com.campusnest.commute.RailNetwork.StationPoint;
import com.campusnest.commute.RailNetwork.Stop;

/**
 * B9: routes through a small made-up network. Stations are about 2 km apart (0.018 degrees of latitude).
 *
 *   West line:   W1 - W2 - W3 - W4 - W5      (north-south, longitude 72.80)
 *   East line:   E1 - E2 - E3 - E4           (north-south, longitude 72.90)
 *   Cross line:  W3 - X1 - E2                (W3 and E2 are shared stations: change there)
 *   W5 and E4 are separate stations 400 m apart, joined by an interchange walk.
 */
class RailNetworkTest {

    private static final double D = 0.018;

    private static StationPoint st(long id, String name, double lat, double lng) {
        return new StationPoint(id, name, lat, lng);
    }

    static final List<StationPoint> STATIONS = List.of(
            st(1, "W1", 19.00, 72.80), st(2, "W2", 19.00 + D, 72.80), st(3, "W3", 19.00 + 2 * D, 72.80),
            st(4, "W4", 19.00 + 3 * D, 72.80), st(5, "W5", 19.00 + 4 * D, 72.80),
            st(11, "E1", 19.00, 72.90), st(12, "E2", 19.00 + D, 72.90), st(13, "E3", 19.00 + 2 * D, 72.90),
            st(14, "E4", 19.00 + 4 * D, 72.8036),
            st(21, "X1", 19.00 + 1.5 * D, 72.85));

    private static List<Stop> stops(long... ids) {
        return java.util.Arrays.stream(ids).mapToObj(id -> new Stop(id, null)).toList();
    }

    static final Line WEST = new Line("WEST", "West line", 2.5, stops(1, 2, 3, 4, 5));
    static final Line EAST = new Line("EAST", "East line", 2.5, stops(11, 12, 13, 14));
    static final Line CROSS = new Line("CROSS", "Cross line", 3.0, stops(3, 21, 12));

    static RailNetwork network(List<Line> lines) {
        return new RailNetwork(STATIONS, lines, List.of(new Interchange(5, 14, 4)), Settings.DEFAULTS);
    }

    @Test
    void aDirectRideIsOneLegWithStopsMinutesAndDirection() {
        // From next to W1 to next to W4.
        Journey j = network(List.of(WEST, EAST, CROSS)).route(19.0005, 72.8005, 19.00 + 3 * D, 72.8005).orElseThrow();
        assertThat(j.fromStation()).isEqualTo("W1");
        assertThat(j.toStation()).isEqualTo("W4");
        assertThat(j.legs()).hasSize(1);
        assertThat(j.legs().get(0).stops()).isEqualTo(3);
        assertThat(j.legs().get(0).minutes()).isEqualTo(8); // 3 stops x 2.5 min, rounded
        assertThat(j.legs().get(0).towards()).isEqualTo("W5");
        assertThat(j.railKm()).isBetween(5.5, 6.5);
        assertThat(j.totalMinutes()).isEqualTo(j.walkToStationMinutes() + 8 + 8 + j.walkFromStationMinutes());
    }

    @Test
    void changingLinesAtASharedStationCostsTheChangeTime() {
        // W1 to E1: West to W3, Cross to E2, East to E1.
        Journey j = network(List.of(WEST, EAST, CROSS)).route(19.0005, 72.8005, 19.0005, 72.9005).orElseThrow();
        assertThat(j.legs()).extracting(RailNetwork.Leg::lineCode).containsExactly("WEST", "CROSS", "EAST");
        assertThat(j.changes()).isEqualTo(2);
        assertThat(j.legs().get(1).changeMinutesBefore()).isEqualTo(Settings.DEFAULTS.changeMinutes());
        assertThat(j.legs().get(2).towards()).isEqualTo("E1");
    }

    @Test
    void separateStationsJoinedByAnInterchangeWalk() {
        // From W4 to E3 with no cross line: West to W5, walk to E4, East to E3.
        Journey j = network(List.of(WEST, EAST)).route(19.00 + 3 * D, 72.8005, 19.00 + 2 * D, 72.9005).orElseThrow();
        assertThat(j.legs()).extracting(RailNetwork.Leg::toStation).containsExactly("W5", "E3");
        assertThat(j.legs().get(1).changeMinutesBefore()).isEqualTo(4 + Settings.DEFAULTS.changeMinutes());
    }

    @Test
    void anAdminTimeChangeMovesTheRoute() {
        // Make the cross line very slow: W1 to E1 now goes round via the W5/E4 interchange instead.
        Line slowCross = new Line("CROSS", "Cross line", 30.0, stops(3, 21, 12));
        Journey j = network(List.of(WEST, EAST, slowCross)).route(19.0005, 72.8005, 19.0005, 72.9005).orElseThrow();
        assertThat(j.legs()).extracting(RailNetwork.Leg::lineCode).containsExactly("WEST", "EAST");
    }

    @Test
    void noTrainForTheSameStationAOneStopHopOrAStationTooFarToWalk() {
        RailNetwork n = network(List.of(WEST, EAST, CROSS));
        // Both ends next to W1: there is nothing to ride.
        assertThat(n.route(19.0005, 72.8005, 18.9995, 72.7995)).isEmpty();
        // Far from every station (about 15 km west).
        assertThat(n.route(19.03, 72.66, 19.00 + 3 * D, 72.8005)).isEmpty();
        // A network with no lines has no train journeys at all.
        assertThat(network(List.of()).route(19.0005, 72.8005, 19.00 + 3 * D, 72.8005)).isEmpty();
    }

    @Test
    void nearestStationsComeWithTheirLinesAndWalkingTime() {
        List<RailNetwork.Nearby> near = network(List.of(WEST, EAST, CROSS)).nearest(19.00 + 2 * D + 0.001, 72.8005, 2);
        assertThat(near.get(0).name()).isEqualTo("W3");
        assertThat(near.get(0).lines()).containsExactly("West line", "Cross line");
        assertThat(near.get(0).walkMinutes()).isLessThan(5);
    }

    @Test
    void aLongGapBetweenStopsTakesLongerThanTheMinutesPerStop() {
        // W1 and W5 as neighbours: 8 km in one hop is at most 45 km/h, so about 11 minutes, not 2.5.
        Line express = new Line("GAP", "Gap line", 2.5, stops(1, 5));
        Journey j = new RailNetwork(STATIONS, List.of(express), List.of(), Settings.DEFAULTS)
                .route(19.0005, 72.8005, 19.00 + 4 * D, 72.8005).orElseThrow();
        assertThat(j.legs().get(0).minutes()).isEqualTo(11);
    }
}
