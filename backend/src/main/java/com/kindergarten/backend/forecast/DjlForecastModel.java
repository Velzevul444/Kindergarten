package com.kindergarten.backend.forecast;

import ai.djl.Model;
import ai.djl.Device;
import ai.djl.engine.Engine;
import ai.djl.ndarray.*;
import ai.djl.ndarray.types.Shape;
import ai.djl.nn.*;
import ai.djl.nn.core.Linear;
import ai.djl.training.*;
import ai.djl.training.loss.Loss;
import ai.djl.training.optimizer.Optimizer;
import ai.djl.training.tracker.Tracker;
import org.springframework.stereotype.Component;
import java.time.YearMonth;
import java.util.*;

@Component
public class DjlForecastModel {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(DjlForecastModel.class);
    private static final int LAGS = 12;
    private static final int MAX_EPOCHS = 220;
    private static final int PATIENCE = 20;
    private static final Object ENGINE_LOCK = new Object();
    private record Fit(long[] predictions, int bestEpoch) {}
    public record Prediction(String month, long count) {}
    public record Validation(String month, long actual, long predicted, long baseline) {}
    public record Result(List<Prediction> forecast, List<Validation> validation, double mae, double baselineMae) {}

    public Result train(List<MonthlySeries.Point> input, YearMonth currentMonth) {
        synchronized (ENGINE_LOCK) {
            return trainSerial(completedHistory(input, currentMonth), currentMonth);
        }
    }

    static List<MonthlySeries.Point> completedHistory(List<MonthlySeries.Point> input, YearMonth currentMonth) {
        Objects.requireNonNull(currentMonth, "Текущий месяц обязателен");
        List<MonthlySeries.Point> history = input.stream()
                .filter(p -> YearMonth.parse(p.month()).isBefore(currentMonth)).toList();
        for (int i = 0; i < history.size(); i++) {
            if (history.get(i).count() < 0) throw new IllegalArgumentException("Отрицательное количество заявлений");
            if (i > 0 && !YearMonth.parse(history.get(i - 1).month()).plusMonths(1)
                    .equals(YearMonth.parse(history.get(i).month())))
                throw new IllegalArgumentException("История должна содержать последовательные месяцы");
        }
        if (!history.isEmpty() && !YearMonth.parse(history.getLast().month()).equals(currentMonth.minusMonths(1)))
            throw new IllegalArgumentException("История должна заканчиваться предыдущим завершённым месяцем");
        return history;
    }

    private Result trainSerial(List<MonthlySeries.Point> history, YearMonth current) {
        if (!MonthlySeries.sufficient(history)) throw new IllegalArgumentException("Недостаточно истории для DJL");
        int split = history.size() - 6;
        List<MonthlySeries.Point> prefix = history.subList(0, split);
        long[] validationForecast = fitPredict(prefix, 6);
        List<Validation> validation = new ArrayList<>();
        double error = 0, baselineError = 0;
        for (int i = 0; i < 6; i++) {
            var actual = history.get(split + i);
            long baseline = history.get(split + i - 12).count();
            validation.add(new Validation(actual.month(), actual.count(), validationForecast[i], baseline));
            error += Math.abs(actual.count() - validationForecast[i]);
            baselineError += Math.abs(actual.count() - baseline);
        }
        long[] next = fitPredict(history, 7);
        List<Prediction> forecast = new ArrayList<>();
        for (int i = 1; i <= 6; i++) forecast.add(new Prediction(current.plusMonths(i).toString(), next[i]));
        return new Result(List.copyOf(forecast), List.copyOf(validation), error / 6, baselineError / 6);
    }

    private long[] fitPredict(List<MonthlySeries.Point> history, int horizon) {
        int split = history.size() - 3;
        Fit selection = fit(history.subList(0, split), 0, MAX_EPOCHS, history.subList(split, history.size()));
        log.info("DJL fit: months={}, selectedEpochs={}, maxEpochs={}, weightDecay={}",
                history.size(), selection.bestEpoch(), MAX_EPOCHS, 1e-4);
        return fit(history, horizon, selection.bestEpoch(), List.of()).predictions();
    }

    private Fit fit(List<MonthlySeries.Point> history, int horizon, int epochs,
                    List<MonthlySeries.Point> validation) {
        Engine engine = Engine.getEngine("PyTorch");
        engine.setRandomSeed(42);
        CountNormalizer normalizer = CountNormalizer.fit(history);
        List<Double> counts = new ArrayList<>(history.stream().map(p -> (double) p.count()).toList());
        YearMonth first = YearMonth.parse(history.getFirst().month());
        int samples = history.size() - LAGS;
        float[][] features = new float[samples][];
        float[][] targets = new float[samples][1];
        for (int i = LAGS; i < history.size(); i++) {
            features[i-LAGS] = features(counts, i, first.plusMonths(i), normalizer);
            targets[i-LAGS][0] = normalizer.normalize(counts.get(i));
        }
        try (Model model = Model.newInstance("enrollment-monthly", Device.cpu(), "PyTorch")) {
            model.setBlock(new SequentialBlock().add(Linear.builder().setUnits(16).build())
                    .add(Activation::relu).add(Linear.builder().setUnits(1).build()).add(Activation::sigmoid));
            var config = new DefaultTrainingConfig(Loss.l2Loss()).optDevices(new Device[]{Device.cpu()})
                    .optOptimizer(Optimizer.adam().optWeightDecays(1e-4f).optLearningRateTracker(Tracker.fixed(0.01f)).build());
            try (Trainer trainer = model.newTrainer(config);
                 NDManager data = NDManager.newBaseManager(Device.cpu(), "PyTorch")) {
                trainer.initialize(new Shape(1, LAGS + 2));
                NDArray x = data.create(features), y = data.create(targets);
                NDArray validationX = null, validationY = null;
                if (!validation.isEmpty()) {
                    List<Double> observed = new ArrayList<>(counts);
                    float[][] vx = new float[validation.size()][];
                    float[][] vy = new float[validation.size()][1];
                    for (int i = 0; i < validation.size(); i++) {
                        var point = validation.get(i);
                        vx[i] = features(observed, observed.size(), YearMonth.parse(point.month()), normalizer);
                        vy[i][0] = normalizer.normalize(point.count());
                        observed.add((double) point.count());
                    }
                    validationX = data.create(vx);
                    validationY = data.create(vy);
                }
                double bestLoss = Double.POSITIVE_INFINITY;
                int bestEpoch = epochs, stale = 0;
                for (int epoch = 0; epoch < epochs; epoch++) {
                    if (Thread.currentThread().isInterrupted()) throw new IllegalStateException("Обучение прервано");
                    try (NDManager step = data.newSubManager(); GradientCollector collector = trainer.newGradientCollector()) {
                        NDArray prediction = trainer.forward(new NDList(x)).singletonOrThrow();
                        prediction.attach(step);
                        NDArray loss = trainer.getLoss().evaluate(new NDList(y), new NDList(prediction));
                        loss.attach(step);
                        collector.backward(loss);
                    }
                    trainer.step();
                    if (validationX != null) {
                        try (NDManager step = data.newSubManager()) {
                            NDArray output = trainer.evaluate(new NDList(validationX)).singletonOrThrow();
                            output.attach(step);
                            NDArray loss = trainer.getLoss().evaluate(new NDList(validationY), new NDList(output));
                            loss.attach(step);
                            double value = loss.getFloat();
                            if (!Double.isFinite(value)) throw new IllegalStateException("Нестабильное обучение DJL");
                            if (value < bestLoss - 1e-6) {
                                bestLoss = value;
                                bestEpoch = epoch + 1;
                                stale = 0;
                            } else if (++stale >= PATIENCE) break;
                        }
                    }
                }
                long[] values = new long[horizon];
                for (int i = 0; i < horizon; i++) {
                    int index = counts.size();
                    try (NDManager step = data.newSubManager()) {
                        NDArray input = step.create(new float[][]{features(counts, index, first.plusMonths(index), normalizer)});
                        NDArray output = trainer.evaluate(new NDList(input)).singletonOrThrow();
                        output.attach(step);
                        double value = normalizer.denormalize(output.getFloat());
                        if (!Double.isFinite(value) || value > normalizer.scale() * 10.0) throw new IllegalStateException("Нестабильный прогноз DJL");
                        value = Math.max(0, value);
                        counts.add(value);
                        values[i] = Math.round(value);
                    }
                }
                return new Fit(values, bestEpoch);
            }
        }
    }
    private static float[] features(List<Double> counts, int index, YearMonth month, CountNormalizer normalizer) {
        float[] result = new float[LAGS + 2];
        for (int j = 0; j < LAGS; j++) result[j] = normalizer.normalize(counts.get(index - LAGS + j));
        double angle = 2 * Math.PI * (month.getMonthValue() - 1) / 12;
        result[LAGS] = (float)Math.sin(angle);
        result[LAGS + 1] = (float)Math.cos(angle);
        return result;
    }
}
