package com.kindergarten.backend.forecast;

import java.time.YearMonth;
import java.util.*;

public final class MonthlySeries {
    public record Point(String month, long count) {}
    private MonthlySeries() {}
    public static List<Point> fill(Map<YearMonth, Long> counts, YearMonth current) {
        YearMonth first = counts.keySet().stream().filter(m -> m.isBefore(current)).min(Comparator.naturalOrder()).orElse(current);
        if (first.isBefore(current.minusMonths(120))) first = current.minusMonths(120);
        List<Point> points = new ArrayList<>();
        for (YearMonth m = first; m.isBefore(current); m = m.plusMonths(1))
            points.add(new Point(m.toString(), counts.getOrDefault(m, 0L)));
        return List.copyOf(points);
    }
    public static boolean sufficient(List<Point> points) {
        return points.size() >= 36 && points.stream().mapToLong(Point::count).sum() >= 30
            && points.stream().filter(p -> p.count() > 0).count() >= 12;
    }
}
