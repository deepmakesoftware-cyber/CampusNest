package com.campusnest.recommendation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * "Best value" listings: the Pareto frontier of (monthly cost, commute minutes), where lower is better for both.
 * A listing is on the frontier when no other listing is at least as cheap AND at least as quick, and strictly
 * better in one of the two. Every other listing is "dominated": some option beats it on both counts.
 *
 * Algorithm (O(n log n)): sort by cost, then minutes; sweep from cheapest to dearest keeping the quickest commute
 * seen so far. A point is on the frontier only if it is quicker than everything cheaper. Identical points are
 * all kept, since none of them beats another.
 */
public final class ParetoFrontier {

    public record Point(Long id, int cost, int minutes) {
    }

    private ParetoFrontier() {
    }

    /** Ids on the frontier, in order of increasing cost. */
    public static List<Long> of(List<Point> points) {
        List<Point> sorted = new ArrayList<>(points);
        sorted.sort(Comparator.comparingInt(Point::cost).thenComparingInt(Point::minutes));
        Set<Long> frontier = new LinkedHashSet<>();
        int quickest = Integer.MAX_VALUE;
        Point last = null;
        for (Point p : sorted) {
            boolean sameAsLastFrontierPoint = last != null && p.cost() == last.cost() && p.minutes() == last.minutes();
            if (p.minutes() < quickest || sameAsLastFrontierPoint) {
                frontier.add(p.id());
                quickest = Math.min(quickest, p.minutes());
                last = p;
            }
        }
        return List.copyOf(frontier);
    }
}
