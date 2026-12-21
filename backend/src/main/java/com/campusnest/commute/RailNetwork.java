package com.campusnest.commute;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.PriorityQueue;
import java.util.Set;

import com.campusnest.common.geo.GeoDistance;

/**
 * B9: the Mumbai suburban railway as a graph, and the fastest door-to-door train journey through it.
 * Plain Java (no Spring, no database), so it is easy to test and to explain.
 *
 * Graph. A node is "standing on line L at station S" (S, L). Edges:
 *   - ride: (S, L) to the next or previous station on L, costing that hop's minutes (admin-set, default
 *     minutes-per-stop of the line);
 *   - change: (S, L1) to (S, L2) at the same station, costing changeMinutes (walk to the platform + wait);
 *   - interchange: (A, L1) to (B, L2) for stations that are separate in the data but one interchange in
 *     real life (Dadar Central/Western), costing the walk + changeMinutes.
 *
 * Search. Multi-source Dijkstra: it starts at once from up to 3 stations within walking distance of the
 * listing (cost = walk + first wait) and ends at any of up to 3 stations within walking distance of the
 * college (cost += walk from the station). Each node also remembers where its journey started and whether
 * it has ridden at least one hop, so "walk to a station and walk away again" or "one stop out and back" is
 * never returned as a train journey.
 *
 * All times are estimates (see docs/ALGORITHMS.md, B9).
 */
public final class RailNetwork {

    public record StationPoint(long id, String name, double lat, double lng) {
    }

    /** One stop of a line. minutesToNext: time to the next stop; null = the line's minutes per stop. */
    public record Stop(long stationId, Double minutesToNext) {
    }

    /**
     * A service pattern, e.g. "Central line, CSMT - Karjat". Stops in running order. forwardTerminus: the
     * "towards" name in running order when the data ends before the real terminus (null = the last stop).
     */
    public record Line(String code, String name, double minutesPerStop, String forwardTerminus, List<Stop> stops) {

        public Line(String code, String name, double minutesPerStop, List<Stop> stops) {
            this(code, name, minutesPerStop, null, stops);
        }
    }

    public record Interchange(long stationA, long stationB, int walkMinutes) {
    }

    public record Settings(int firstWaitMinutes, int changeMinutes, int maxWalkMinutes) {
        public static final Settings DEFAULTS = new Settings(8, 6, 25);
    }

    /** One train ride without changing. changeMinutesBefore: time to change onto this train (0 for the first leg). */
    public record Leg(String lineCode, String lineName, String towards, String fromStation, String toStation, int stops,
            int minutes, double km, int changeMinutesBefore) {
    }

    public record Journey(String fromStation, String toStation, int walkToStationMinutes, int waitMinutes,
            List<Leg> legs, int walkFromStationMinutes, double railKm) {

        public int totalMinutes() {
            int ride = legs.stream().mapToInt(l -> l.minutes() + l.changeMinutesBefore()).sum();
            return walkToStationMinutes + waitMinutes + ride + walkFromStationMinutes;
        }

        public int changes() {
            return Math.max(0, legs.size() - 1);
        }
    }

    /** A station near a point, for "nearest station" (B22) and for explaining journeys. */
    public record Nearby(String name, double distanceKm, int walkMinutes, List<String> lines) {
    }

    static final int CANDIDATE_STATIONS = 3;
    static final double MIN_RAIL_KM = 2.0;
    /** Fastest average speed assumed between two stops of a slow train, including slowing down and starting. */
    static final double MAX_KMH = 45.0;
    private static final double LINE_PREFERENCE = 0.0001; // tie-break: prefer earlier (main) lines

    private final Map<Long, StationPoint> stations = new HashMap<>();
    private final List<Line> lines;
    private final Settings settings;
    private final Map<Long, List<Integer>> linesAtStation = new HashMap<>();
    private final Map<Long, List<Interchange>> interchangesAt = new HashMap<>();

    public RailNetwork(List<StationPoint> stationList, List<Line> lines, List<Interchange> interchanges, Settings settings) {
        for (StationPoint s : stationList) {
            stations.put(s.id(), s);
        }
        this.lines = List.copyOf(lines);
        this.settings = settings;
        for (int li = 0; li < this.lines.size(); li++) {
            for (Stop stop : this.lines.get(li).stops()) {
                if (!stations.containsKey(stop.stationId())) {
                    throw new IllegalArgumentException("Line " + this.lines.get(li).code() + " uses unknown station " + stop.stationId());
                }
                List<Integer> at = linesAtStation.computeIfAbsent(stop.stationId(), k -> new ArrayList<>());
                if (!at.contains(li)) {
                    at.add(li);
                }
            }
        }
        for (Interchange i : interchanges) {
            interchangesAt.computeIfAbsent(i.stationA(), k -> new ArrayList<>()).add(i);
            interchangesAt.computeIfAbsent(i.stationB(), k -> new ArrayList<>())
                    .add(new Interchange(i.stationB(), i.stationA(), i.walkMinutes()));
        }
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }

    public Settings settings() {
        return settings;
    }

    /** Stations on at least one line, nearest first. */
    public List<Nearby> nearest(double lat, double lng, int max) {
        return servedStations().stream()
                .sorted(Comparator.comparingDouble(s -> GeoDistance.kilometres(lat, lng, s.lat(), s.lng())))
                .limit(max)
                .map(s -> {
                    double km = GeoDistance.kilometres(lat, lng, s.lat(), s.lng());
                    Set<String> names = new LinkedHashSet<>();
                    for (int li : linesAtStation.get(s.id())) {
                        names.add(lines.get(li).name());
                    }
                    return new Nearby(s.name(), GeoDistance.rounded(km), CommuteModel.walkMinutes(km), List.copyOf(names));
                })
                .toList();
    }

    private List<StationPoint> servedStations() {
        return linesAtStation.keySet().stream().map(stations::get).toList();
    }

    /** The minutes used for each hop of a line (measured or estimated), for the admin page. */
    public List<Double> hopMinutes(String lineCode) {
        for (Line line : lines) {
            if (line.code().equals(lineCode)) {
                List<Double> result = new ArrayList<>();
                for (int i = 0; i + 1 < line.stops().size(); i++) {
                    result.add(Math.round(hop(line, i) * 10) / 10.0);
                }
                return result;
            }
        }
        return List.of();
    }

    // ---------- Dijkstra ----------

    /**
     * Search state: station, line index, the station this journey started from, and whether at least one hop
     * has been ridden. A journey may only end after riding, at a station other than where it started (no
     * "one stop out and back").
     */
    private record Node(long station, int line, long start, boolean ridden) {

        boolean canFinish() {
            return ridden && station != start;
        }
    }

    /** How a node was reached, for rebuilding the journey. */
    private record Step(Node from, String kind, double minutes) {
    }

    private record Entry(Node node, double cost) {
    }

    public Optional<Journey> route(double fromLat, double fromLng, double toLat, double toLng) {
        if (lines.isEmpty()) {
            return Optional.empty();
        }
        Map<Long, Integer> walkTo = walkable(fromLat, fromLng);
        Map<Long, Integer> walkFrom = walkable(toLat, toLng);
        if (walkTo.isEmpty() || walkFrom.isEmpty()) {
            return Optional.empty();
        }

        Map<Node, Double> best = new HashMap<>();
        Map<Node, Step> how = new HashMap<>();
        PriorityQueue<Entry> queue = new PriorityQueue<>(Comparator.comparingDouble(Entry::cost));
        for (Map.Entry<Long, Integer> start : walkTo.entrySet()) {
            for (int li : linesAtStation.get(start.getKey())) {
                Node n = new Node(start.getKey(), li, start.getKey(), false);
                double cost = start.getValue() + settings.firstWaitMinutes();
                if (cost < best.getOrDefault(n, Double.MAX_VALUE)) {
                    best.put(n, cost);
                    how.put(n, new Step(null, "start", 0));
                    queue.add(new Entry(n, cost));
                }
            }
        }

        Node arrived = null;
        double arrivedCost = Double.MAX_VALUE;
        while (!queue.isEmpty()) {
            Entry e = queue.poll();
            if (e.cost() > best.getOrDefault(e.node(), Double.MAX_VALUE)) {
                continue; // stale entry
            }
            if (e.cost() >= arrivedCost) {
                break; // everything left is slower than the best complete journey
            }
            Node n = e.node();
            Integer walkOut = walkFrom.get(n.station());
            if (n.canFinish() && walkOut != null && e.cost() + walkOut < arrivedCost) {
                arrivedCost = e.cost() + walkOut;
                arrived = n;
            }
            for (Edge edge : edges(n)) {
                double cost = e.cost() + edge.minutes();
                if (cost < best.getOrDefault(edge.to(), Double.MAX_VALUE)) {
                    best.put(edge.to(), cost);
                    how.put(edge.to(), new Step(n, edge.kind(), edge.minutes()));
                    queue.add(new Entry(edge.to(), cost));
                }
            }
        }
        if (arrived == null) {
            return Optional.empty();
        }
        Journey j = rebuild(arrived, how, walkTo, walkFrom.get(arrived.station()));
        if (j.railKm() < MIN_RAIL_KM) {
            return Optional.empty(); // a one-stop hop: walking or an auto is better
        }
        return Optional.of(j);
    }

    private record Edge(Node to, String kind, double minutes) {
    }

    private List<Edge> edges(Node n) {
        List<Edge> out = new ArrayList<>();
        Line line = lines.get(n.line());
        List<Stop> stops = line.stops();
        for (int i = 0; i < stops.size(); i++) {
            if (stops.get(i).stationId() != n.station()) {
                continue;
            }
            double preference = n.line() * LINE_PREFERENCE;
            if (i + 1 < stops.size()) {
                out.add(new Edge(new Node(stops.get(i + 1).stationId(), n.line(), n.start(), true), "ride", hop(line, i) + preference));
            }
            if (i > 0) {
                out.add(new Edge(new Node(stops.get(i - 1).stationId(), n.line(), n.start(), true), "ride", hop(line, i - 1) + preference));
            }
        }
        for (int other : linesAtStation.get(n.station())) {
            if (other != n.line()) {
                out.add(new Edge(new Node(n.station(), other, n.start(), n.ridden()), "change", settings.changeMinutes()));
            }
        }
        for (Interchange i : interchangesAt.getOrDefault(n.station(), List.of())) {
            for (int other : linesAtStation.getOrDefault(i.stationB(), List.of())) {
                out.add(new Edge(new Node(i.stationB(), other, n.start(), n.ridden()), "change",
                        i.walkMinutes() + settings.changeMinutes()));
            }
        }
        return out;
    }

    /**
     * Minutes from stop i to stop i+1 of a line: an administrator's measured time if set, else the line's
     * minutes per stop, but never faster than MAX_KMH (long gaps such as Mankhurd - Vashi take longer).
     */
    private double hop(Line line, int i) {
        Double m = line.stops().get(i).minutesToNext();
        if (m != null) {
            return m;
        }
        double km = distance(line.stops().get(i).stationId(), line.stops().get(i + 1).stationId());
        return Math.max(line.minutesPerStop(), km / MAX_KMH * 60);
    }

    /** Up to 3 nearest served stations within the walking limit, with their walking minutes. */
    private Map<Long, Integer> walkable(double lat, double lng) {
        Map<Long, Integer> result = new HashMap<>();
        servedStations().stream()
                .sorted(Comparator.comparingDouble(s -> GeoDistance.kilometres(lat, lng, s.lat(), s.lng())))
                .limit(CANDIDATE_STATIONS)
                .forEach(s -> {
                    int walk = CommuteModel.walkMinutes(GeoDistance.kilometres(lat, lng, s.lat(), s.lng()));
                    if (walk <= settings.maxWalkMinutes()) {
                        result.put(s.id(), walk);
                    }
                });
        return result;
    }

    // ---------- Turning the path into legs ----------

    private Journey rebuild(Node end, Map<Node, Step> how, Map<Long, Integer> walkTo, int walkFromMinutes) {
        List<Node> path = new ArrayList<>();
        List<Step> steps = new ArrayList<>();
        for (Node n = end; n != null; n = how.get(n).from()) {
            path.add(n);
            steps.add(how.get(n));
        }
        Collections.reverse(path);
        Collections.reverse(steps);

        List<Leg> legs = new ArrayList<>();
        double railKm = 0;
        int pendingChange = 0;
        int i = 1;
        while (i < path.size()) {
            if (!steps.get(i).kind().equals("ride")) {
                pendingChange += (int) Math.round(steps.get(i).minutes());
                i++;
                continue;
            }
            int lineIndex = path.get(i).line();
            Node legStart = path.get(i - 1);
            double minutes = 0;
            double km = 0;
            int hops = 0;
            Node last = legStart;
            while (i < path.size() && steps.get(i).kind().equals("ride") && path.get(i).line() == lineIndex) {
                minutes += steps.get(i).minutes();
                km += distance(last.station(), path.get(i).station());
                last = path.get(i);
                hops++;
                i++;
            }
            Line line = lines.get(lineIndex);
            legs.add(new Leg(line.code(), line.name(), towards(line, legStart.station(), last.station()),
                    stations.get(legStart.station()).name(), stations.get(last.station()).name(), hops,
                    (int) Math.round(minutes), GeoDistance.rounded(km), pendingChange));
            railKm += km;
            pendingChange = 0;
        }
        long first = path.get(0).station();
        return new Journey(stations.get(first).name(), stations.get(end.station()).name(), walkTo.get(first),
                settings.firstWaitMinutes(), legs, walkFromMinutes, GeoDistance.rounded(railKm));
    }

    private double distance(long a, long b) {
        StationPoint x = stations.get(a);
        StationPoint y = stations.get(b);
        return GeoDistance.kilometres(x.lat(), x.lng(), y.lat(), y.lng());
    }

    /** The terminus in the direction of travel, as on the train's indicator ("towards Virar"). */
    private String towards(Line line, long from, long to) {
        int a = -1;
        int b = -1;
        for (int k = 0; k < line.stops().size(); k++) {
            long id = line.stops().get(k).stationId();
            if (id == from && a < 0) {
                a = k;
            }
            if (id == to && b < 0) {
                b = k;
            }
        }
        if (b > a && line.forwardTerminus() != null) {
            return line.forwardTerminus();
        }
        Stop end = b > a ? line.stops().get(line.stops().size() - 1) : line.stops().get(0);
        return stations.get(end.stationId()).name();
    }
}
