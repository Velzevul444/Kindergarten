package com.kindergarten.backend.forecast;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.assertj.core.api.Assertions.*;

class CountNormalizerTest {
    @Test
    void normalizesCountsAndReversesToOriginalUnits() {
        var normalizer = CountNormalizer.fit(List.of(new MonthlySeries.Point("2025-01", 10),
                new MonthlySeries.Point("2025-02", 40)));
        assertThat(normalizer.scale()).isEqualTo(80);
        assertThat(normalizer.normalize(40)).isEqualTo(0.5f);
        assertThat(normalizer.denormalize(normalizer.normalize(10))).isEqualTo(10);
        // A later observation cannot refit the training scale.
        assertThat(normalizer.normalize(160)).isEqualTo(2f);
        assertThat(normalizer.scale()).isEqualTo(80);
    }

    @Test
    void handlesZeroAndConstantSeriesWithoutDivisionByZero() {
        var zeros = CountNormalizer.fit(List.of(new MonthlySeries.Point("2025-01", 0)));
        assertThat(zeros.normalize(0)).isZero();
        assertThat(zeros.scale()).isPositive();
        var constant = CountNormalizer.fit(List.of(new MonthlySeries.Point("2025-01", 7),
                new MonthlySeries.Point("2025-02", 7)));
        assertThat(constant.denormalize(constant.normalize(7))).isEqualTo(7);
        assertThatThrownBy(() -> CountNormalizer.fit(List.of(new MonthlySeries.Point("2025-01", -1))))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
