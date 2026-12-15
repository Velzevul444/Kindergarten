package com.kindergarten.backend.forecast;

import org.junit.jupiter.api.Test;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

class MonthlySeriesTest {
    @Test
    void fillsMissingMonthsAndExcludesTheIncompleteCurrentMonth() {
        YearMonth current = YearMonth.of(2026, 11);
        Map<YearMonth, Long> counts = new TreeMap<>();
        counts.put(YearMonth.of(2025, 1), 4L);
        counts.put(YearMonth.of(2025, 3), 2L);
        counts.put(current, 10L);

        List<MonthlySeries.Point> points = MonthlySeries.fill(counts, current);

        assertThat(points).hasSize(22);
        assertThat(points.get(0)).isEqualTo(new MonthlySeries.Point("2025-01", 4));
        assertThat(points.get(1)).isEqualTo(new MonthlySeries.Point("2025-02", 0));
        assertThat(points.getLast()).isEqualTo(new MonthlySeries.Point("2026-10", 0));
    }

    @Test
    void requiresEnoughHistoryAndRealApplicationVolume() {
        List<MonthlySeries.Point> sparse = new ArrayList<>();
        List<MonthlySeries.Point> sufficient = new ArrayList<>();
        for (int i = 0; i < 36; i++) {
            sparse.add(new MonthlySeries.Point(YearMonth.of(2023, 1).plusMonths(i).toString(), i < 4 ? 25 : 0));
            sufficient.add(new MonthlySeries.Point(YearMonth.of(2023, 1).plusMonths(i).toString(), i < 30 ? 1 : 0));
        }

        assertThat(MonthlySeries.sufficient(sparse)).isFalse();
        List<MonthlySeries.Point> belowMinimum = new ArrayList<>(sufficient);
        belowMinimum.set(0, new MonthlySeries.Point("2023-01", 0));
        assertThat(MonthlySeries.sufficient(belowMinimum)).isFalse();
        assertThat(MonthlySeries.sufficient(sufficient)).isTrue();
        assertThat(MonthlySeries.sufficient(sufficient.subList(0, 35))).isFalse();
    }
}
