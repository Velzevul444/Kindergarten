package com.kindergarten.backend.forecast;

import java.util.List;

public record CountNormalizer(double scale) {
    public CountNormalizer {
        if (!Double.isFinite(scale) || scale <= 0) throw new IllegalArgumentException("Некорректный масштаб");
    }

    public static CountNormalizer fit(List<MonthlySeries.Point> training) {
        if (training.isEmpty() || training.stream().anyMatch(p -> p.count() < 0))
            throw new IllegalArgumentException("Нужна непустая история неотрицательных значений");
        return new CountNormalizer(2.0 * Math.max(1, training.stream().mapToLong(MonthlySeries.Point::count).max().orElseThrow()));
    }

    public float normalize(double count) { return (float) (count / scale); }
    public double denormalize(float value) { return value * scale; }
}
