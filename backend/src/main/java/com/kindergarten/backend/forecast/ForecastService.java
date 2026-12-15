package com.kindergarten.backend.forecast;

import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;

@Service
public class ForecastService implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(ForecastService.class);
    private final JdbcTemplate jdbc;
    private final DjlForecastModel model;
    private final Clock clock;
    private final ExecutorService executor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "djl-forecast"); t.setDaemon(true); return t;
    });
    private volatile Training job = new Training(List.of(), "untrained", null, null, "");
    private record Training(List<MonthlySeries.Point> input, String status, DjlForecastModel.Result result, Instant trainedAt, String error) {}
    public record Summary(List<MonthlySeries.Point> history, String currentMonth, long currentCount,
            long total, Map<String, Long> byStatus, long futureDated, int requiredMonths,
            int requiredRecords, int activeMonths, boolean canTrain, String state,
            DjlForecastModel.Result result, Instant trainedAt, String message) {}

    @Autowired
    public ForecastService(JdbcTemplate jdbc, DjlForecastModel model) { this(jdbc, model, Clock.systemUTC()); }
    ForecastService(JdbcTemplate jdbc, DjlForecastModel model, Clock clock) { this.jdbc=jdbc; this.model=model; this.clock=clock; }

    public Summary summary() {
        LocalDate today = LocalDate.now(clock);
        YearMonth current = YearMonth.from(today);
        Map<YearMonth, Long> counts = new TreeMap<>();
        jdbc.query("SELECT EXTRACT(YEAR FROM created_at) AS y, EXTRACT(MONTH FROM created_at) AS m, COUNT(*) AS n FROM public.enrollments WHERE created_at <= ? GROUP BY EXTRACT(YEAR FROM created_at), EXTRACT(MONTH FROM created_at)",
                rs -> { counts.put(YearMonth.of(rs.getInt("y"), rs.getInt("m")), rs.getLong("n")); }, java.sql.Date.valueOf(today));
        Map<String, Long> statuses = new LinkedHashMap<>();
        jdbc.query("SELECT status, COUNT(*) AS n FROM public.enrollments WHERE created_at <= ? GROUP BY status ORDER BY status",
                rs -> { statuses.put(rs.getString("status"), rs.getLong("n")); }, java.sql.Date.valueOf(today));
        long future = jdbc.queryForObject("SELECT COUNT(*) FROM public.enrollments WHERE created_at > ?", Long.class, java.sql.Date.valueOf(today));
        List<MonthlySeries.Point> history = MonthlySeries.fill(counts, current);
        boolean enough = MonthlySeries.sufficient(history);
        Training snapshot = job;
        boolean matches = snapshot.input().equals(history);
        String state = !enough ? "insufficient" : snapshot.status().equals("training") ? "training" : matches ? snapshot.status() : "untrained";
        DjlForecastModel.Result result = matches && "ready".equals(state) ? snapshot.result() : null;
        String message = switch (state) {
            case "insufficient" -> "Для обучения нужны минимум 36 завершённых месяцев, 30 заявлений в них и 12 месяцев с заявлениями. Добавляйте исторические данные с настоящими датами.";
            case "training" -> "Обучение DJL на CPU. Первый запуск может занять несколько минут: загружается PyTorch.";
            case "error" -> snapshot.error();
            case "ready" -> result.mae() > result.baselineMae() ? "На проверочном периоде DJL хуже сезонного базового прогноза. Используйте результат осторожно." : "Прогноз рассчитан. Ошибка проверена на последних 6 завершённых месяцах; это не гарантия будущей точности.";
            default -> "Данные готовы. Нажмите «Прогнозировать». После изменения истории требуется повторное обучение.";
        };
        boolean demoData = jdbc.queryForObject("SELECT COUNT(*) FROM public.enrollments e JOIN public.parents p ON p.id=e.parent_id WHERE p.email LIKE 'forecast-demo-%@example.invalid'", Long.class) > 0;
        if (demoData) message = "Учебные данные: прогноз демонстрирует работу модели и не отражает реальный спрос. " + message;
        else if (history.stream().mapToLong(MonthlySeries.Point::count).sum() < 100)
            message = "Мало заявлений: прогноз экспериментальный, его точность ограничена. " + message;
        return new Summary(history, current.toString(), counts.getOrDefault(current,0L), statuses.values().stream().mapToLong(Long::longValue).sum(),
                statuses, future, 36, 30, (int)history.stream().filter(p -> p.count()>0).count(), enough, state, result,
                result == null ? null : snapshot.trainedAt(), message);
    }

    public synchronized Summary train() {
        Summary data = summary();
        if (!data.canTrain() || "training".equals(data.state()) || "ready".equals(data.state())) return data;
        List<MonthlySeries.Point> input = data.history();
        job = new Training(input, "training", null, null, "");
        executor.submit(() -> {
            try {
                DjlForecastModel.Result result = model.train(input, YearMonth.parse(data.currentMonth()));
                job = new Training(input, "ready", result, clock.instant(), "");
                log.info("DJL forecast trained months={} MAE={} baselineMAE={}", input.size(), result.mae(), result.baselineMae());
            } catch (Exception | LinkageError error) {
                log.warn("DJL forecast training failed", error);
                job = new Training(input, "error", null, null,
                        "Не удалось рассчитать прогноз. Причина сохранена в журнале сервера; повторите попытку.");
            }
        });
        return summary();
    }
    @PreDestroy public void close() { executor.shutdownNow(); }
}
