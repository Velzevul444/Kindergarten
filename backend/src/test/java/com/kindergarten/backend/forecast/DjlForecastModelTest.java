package com.kindergarten.backend.forecast;

import org.junit.jupiter.api.Test;

import java.time.YearMonth;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.*;

class DjlForecastModelTest {
    @Test
    void trainsOnSmallSparseDemoHistory() {
        var history = IntStream.range(0,36).mapToObj(index -> new MonthlySeries.Point(
                YearMonth.of(2023,11).plusMonths(index).toString(), index == 12 || index == 24 ? 0 : index == 35 ? 6 : 1)).toList();
        var result = new DjlForecastModel().train(history, YearMonth.parse(history.getLast().month()).plusMonths(1));
        assertThat(result.forecast()).hasSize(6).allSatisfy(point -> assertThat(point.count()).isGreaterThanOrEqualTo(0));
        assertThat(result.forecast().getFirst().month()).isEqualTo("2026-12");
        assertThat(result.mae()).isFinite();
    }

    @Test
    void trainsOnMonthlyCountsAndReturnsValidatedNonnegativeForecasts() {
        List<MonthlySeries.Point> history = IntStream.range(0, 36)
                .mapToObj(index -> new MonthlySeries.Point(
                        YearMonth.of(2023, 1).plusMonths(index).toString(),
                        10L + index % 12))
                .toList();

        DjlForecastModel.Result result = new DjlForecastModel().train(history, YearMonth.parse(history.getLast().month()).plusMonths(1));

        assertThat(result.forecast()).hasSize(6).allSatisfy(point -> assertThat(point.count()).isGreaterThanOrEqualTo(0));
        assertThat(result.forecast()).extracting(DjlForecastModel.Prediction::month)
                .containsExactly("2026-02", "2026-03", "2026-04", "2026-05", "2026-06", "2026-07");
        assertThat(result.validation()).hasSize(6);
        assertThat(result.baselineMae()).isZero();
        assertThat(result.mae()).isFinite();
        assertThat(result.baselineMae()).isFinite();
    }
    @Test
    void stripsIncompleteAndFutureMonthsWithoutDroppingLastCompletedMonth() {
        var input = List.of(new MonthlySeries.Point("2026-10", 30),
                new MonthlySeries.Point("2026-11", 40),
                new MonthlySeries.Point("2026-12", 1),
                new MonthlySeries.Point("2027-01", 999));
        assertThat(DjlForecastModel.completedHistory(input, YearMonth.of(2026, 12)))
                .containsExactly(input.get(0), input.get(1));
        assertThatThrownBy(() -> DjlForecastModel.completedHistory(
                List.of(input.get(0)), YearMonth.of(2026, 12)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void holdoutCountsDoNotLeakIntoTrainingOrNormalization() {
        var history = IntStream.range(0, 36).mapToObj(i -> new MonthlySeries.Point(
                YearMonth.of(2023, 1).plusMonths(i).toString(), 20 + i % 12)).toList();
        var changed = new java.util.ArrayList<>(history);
        for (int i = 30; i < 36; i++) changed.set(i,
                new MonthlySeries.Point(history.get(i).month(), 1000));
        var model = new DjlForecastModel();
        var first = model.train(history, YearMonth.of(2026, 1));
        var second = model.train(changed, YearMonth.of(2026, 1));
        assertThat(first.validation()).extracting(DjlForecastModel.Validation::predicted)
                .isEqualTo(second.validation().stream().map(DjlForecastModel.Validation::predicted).toList());
        assertThat(first.mae()).isNotEqualTo(second.mae());
    }
}
