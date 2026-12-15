package com.kindergarten.backend.forecast;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.time.*;
import java.util.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class ForecastServiceTest {
    @Test
    void aggregatesWebsiteTableAndExcludesCurrentAndFutureFromTraining() {
        JdbcTemplate jdbc = database();
        jdbc.update("INSERT INTO enrollments(created_at,status) VALUES ('2026-09-03','New'),('2026-09-04','Review'),('2026-11-20','New'),('2026-11-27','New')");
        DjlForecastModel model = mock(DjlForecastModel.class);
        try (var service = service(jdbc, model)) {
            var result = service.train();
            assertThat(result.total()).isEqualTo(3);
            assertThat(result.currentCount()).isEqualTo(1);
            assertThat(result.futureDated()).isEqualTo(1);
            assertThat(result.byStatus()).containsEntry("New", 2L).containsEntry("Review", 1L);
            assertThat(result.history()).containsExactly(new MonthlySeries.Point("2026-09",2),new MonthlySeries.Point("2026-10",0));
            assertThat(result.state()).isEqualTo("insufficient");
            verifyNoInteractions(model);
        }
    }

    @Test
    void invalidatesCachedResultWhenHistoryChanges() throws Exception {
        JdbcTemplate jdbc = database();
        for (int i=0;i<36;i++) for(int j=0;j<4;j++)
            jdbc.update("INSERT INTO enrollments(created_at,status) VALUES (?, 'New')", java.sql.Date.valueOf(LocalDate.of(2023,11,1).plusMonths(i)));
        DjlForecastModel model = mock(DjlForecastModel.class);
        when(model.train(anyList(), any(YearMonth.class))).thenReturn(new DjlForecastModel.Result(List.of(),List.of(),1,2));
        try (var service = service(jdbc, model)) {
            service.train();
            long end = System.nanoTime()+5_000_000_000L;
            while(service.summary().state().equals("training") && System.nanoTime()<end) Thread.sleep(10);
            assertThat(service.summary().state()).isEqualTo("ready");
            service.train();
            verify(model,times(1)).train(anyList(), any(YearMonth.class));
            jdbc.update("INSERT INTO enrollments(created_at,status) VALUES ('2026-10-02','New')");
            assertThat(service.summary().state()).isEqualTo("untrained");
            assertThat(service.summary().result()).isNull();
        }
    }

    private JdbcTemplate database() {
        var jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:"+UUID.randomUUID()+";DB_CLOSE_DELAY=-1", "sa", ""));
        jdbc.execute("CREATE TABLE enrollments(created_at DATE, status VARCHAR(30), child_name VARCHAR(100))");
        jdbc.execute("CREATE TABLE parents(id INTEGER, email VARCHAR(150))");
        jdbc.execute("ALTER TABLE enrollments ADD parent_id INTEGER");
        return jdbc;
    }
    private ForecastService service(JdbcTemplate jdbc, DjlForecastModel model) {
        return new ForecastService(jdbc, model, Clock.fixed(Instant.parse("2026-11-26T10:00:00Z"),ZoneOffset.UTC));
    }
}
