package com.campusnest.commute;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.campusnest.common.error.ApiException;

/**
 * B9: builds the RailNetwork from the database (V17) and lets an administrator tune its times.
 * The built network is cached and rebuilt after every admin change.
 */
@Service
public class RailNetworkService {

    // shortcut: per-server cache; with several backend servers an admin edit would reach the others only on restart.
    private volatile RailNetwork cached;

    private final RailLineRepository lines;
    private final RailSegmentTimeRepository segments;
    private final RailInterchangeRepository interchanges;
    private final RailSettingsRepository settings;

    public RailNetworkService(RailLineRepository lines, RailSegmentTimeRepository segments,
            RailInterchangeRepository interchanges, RailSettingsRepository settings) {
        this.lines = lines;
        this.segments = segments;
        this.interchanges = interchanges;
        this.settings = settings;
    }

    @Transactional(readOnly = true)
    public RailNetwork network() {
        RailNetwork n = cached;
        if (n == null) {
            n = build();
            cached = n;
        }
        return n;
    }

    private RailNetwork build() {
        Map<String, Double> measured = new HashMap<>();
        for (RailSegmentTime t : segments.findAll()) {
            measured.put(key(t.getStationA(), t.getStationB()), t.getMinutes().doubleValue());
        }
        Map<Long, RailNetwork.StationPoint> points = new LinkedHashMap<>();
        List<RailNetwork.Line> result = new ArrayList<>();
        for (RailLine line : lines.findAllWithStops()) {
            List<RailLineStop> stops = line.getStops();
            List<RailNetwork.Stop> netStops = new ArrayList<>();
            for (int i = 0; i < stops.size(); i++) {
                Station s = stops.get(i).getStation();
                points.putIfAbsent(s.getId(), new RailNetwork.StationPoint(s.getId(), s.getName(), s.lat(), s.lng()));
                Double next = i + 1 < stops.size()
                        ? measured.get(key(s.getId(), stops.get(i + 1).getStation().getId()))
                        : null;
                netStops.add(new RailNetwork.Stop(s.getId(), next));
            }
            result.add(new RailNetwork.Line(line.getCode(), line.getName(), line.getMinutesPerStop().doubleValue(),
                    line.getForwardTerminus(), netStops));
        }
        List<RailNetwork.Interchange> links = interchanges.findAll().stream()
                .map(i -> new RailNetwork.Interchange(i.getStationA(), i.getStationB(), i.getWalkMinutes()))
                .toList();
        RailNetwork.Settings s = settings.findById(1).map(RailSettings::toSettings).orElse(RailNetwork.Settings.DEFAULTS);
        return new RailNetwork(new ArrayList<>(points.values()), result, links, s);
    }

    private static String key(long a, long b) {
        return Math.min(a, b) + "-" + Math.max(a, b);
    }

    // ---------- Admin ----------

    public record StopView(long stationId, String station, Double minutesToNext, boolean measured) {
    }

    public record LineView(String code, String name, double minutesPerStop, List<StopView> stops) {
    }

    public record AdminView(RailNetwork.Settings settings, List<LineView> lines) {
    }

    @Transactional(readOnly = true)
    public AdminView adminView() {
        return adminView(network());
    }

    private AdminView adminView(RailNetwork net) {
        Map<String, Double> measured = new HashMap<>();
        for (RailSegmentTime t : segments.findAll()) {
            measured.put(key(t.getStationA(), t.getStationB()), t.getMinutes().doubleValue());
        }
        List<LineView> views = new ArrayList<>();
        for (RailLine line : lines.findAllWithStops()) {
            List<Double> hops = net.hopMinutes(line.getCode());
            List<RailLineStop> stops = line.getStops();
            List<StopView> sv = new ArrayList<>();
            for (int i = 0; i < stops.size(); i++) {
                Station s = stops.get(i).getStation();
                boolean last = i + 1 == stops.size();
                sv.add(new StopView(s.getId(), s.getName(), last ? null : hops.get(i),
                        !last && measured.containsKey(key(s.getId(), stops.get(i + 1).getStation().getId()))));
            }
            views.add(new LineView(line.getCode(), line.getName(), line.getMinutesPerStop().doubleValue(), sv));
        }
        return new AdminView(net.settings(), views);
    }

    @Transactional
    public AdminView updateSettings(Long adminId, int firstWait, int change, int maxWalk) {
        settings.findById(1).orElseThrow().update(firstWait, change, maxWalk, adminId);
        return changed();
    }

    @Transactional
    public AdminView updateLine(String code, BigDecimal minutesPerStop) {
        lines.findById(code)
                .orElseThrow(() -> ApiException.notFound("RAIL_LINE_NOT_FOUND", "There is no such line."))
                .setMinutesPerStop(minutesPerStop);
        return changed();
    }

    /** Sets (or with null clears) the measured time between two neighbouring stations. */
    @Transactional
    public AdminView setSegment(Long adminId, long stationA, long stationB, BigDecimal minutes) {
        boolean neighbours = lines.findAllWithStops().stream().anyMatch(l -> {
            List<RailLineStop> s = l.getStops();
            for (int i = 0; i + 1 < s.size(); i++) {
                long x = s.get(i).getStation().getId();
                long y = s.get(i + 1).getStation().getId();
                if ((x == stationA && y == stationB) || (x == stationB && y == stationA)) {
                    return true;
                }
            }
            return false;
        });
        if (!neighbours) {
            throw ApiException.badRequest("NOT_NEIGHBOURS", "These two stations are not next to each other on any line.");
        }
        var existing = segments.findByStationAAndStationB(Math.min(stationA, stationB), Math.max(stationA, stationB));
        if (minutes == null) {
            existing.ifPresent(segments::delete);
        } else if (existing.isPresent()) {
            existing.get().set(minutes, adminId);
        } else {
            segments.save(new RailSegmentTime(stationA, stationB, minutes, adminId));
        }
        return changed();
    }

    /** Rebuilds for the answer; the shared cache is cleared only once the change is committed. */
    private AdminView changed() {
        segments.flush();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                cached = null;
            }
        });
        return adminView(build());
    }
}
