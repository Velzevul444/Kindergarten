package ru.mirea.kindergarten.android.ui;

import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;

import com.google.android.material.card.MaterialCardView;

import java.util.Locale;
import java.util.Map;

import ru.mirea.kindergarten.android.model.Models;
import ru.mirea.kindergarten.android.util.EnrollmentPresentation;

final class DashboardScreens {
    private final MainActivity host;

    DashboardScreens(MainActivity host) {
        this.host = host;
    }

    void showHome() {
        if (host.currentUser == null) {
            host.showLogin(null);
            return;
        }
        LinearLayout content = host.page("Место сад", null, true);
        MaterialCardView welcomeCard = Ui.card(host);
        welcomeCard.setCardBackgroundColor(0xff315f8c);
        LinearLayout welcome = Ui.vertical(host);
        welcome.setPadding(Ui.dp(host, 18), Ui.dp(host, 18), Ui.dp(host, 18), Ui.dp(host, 18));
        TextView greeting = Ui.text(host, "ДОБРО ПОЖАЛОВАТЬ", 12);
        greeting.setTextColor(0xffd2e2f0);
        Ui.add(welcome, greeting, host);
        TextView userName = Ui.heading(host,
                host.currentUser.name == null ? "Пользователь" : host.currentUser.name);
        userName.setTextColor(0xffffffff);
        userName.setTextSize(24);
        Ui.add(welcome, userName, host);
        TextView userMeta = Ui.text(host,
                host.currentUser.email + " · " + host.rolesText(host.currentUser.roles), 14);
        userMeta.setTextColor(0xffe3edf6);
        Ui.add(welcome, userMeta, host);
        welcomeCard.addView(welcome);
        Ui.add(content, welcomeCard, host);

        Ui.gap(content, host, 8);
        Ui.add(content, Ui.heading(host, "Рабочее пространство"), host);
        Ui.add(content, homeAction("Аналитика и прогноз",
                "Сводка, история и прогноз поступления заявлений", host::showAnalytics), host);
        Ui.add(content, homeAction("Заявления",
                "Поиск, фильтры, карточки и массовые операции", () -> host.showItems(0)), host);
        Ui.add(content, homeAction("Группы детского сада",
                "Справочник групп и доступности", host::showReferences), host);
        if (host.isAdmin()) {
            Ui.add(content, homeAction("Пользователи",
                    "Управление доступом и ролями", () -> host.showUsers(0)), host);
            Ui.add(content, homeAction("Журнал аудита",
                    "История действий в системе", () -> host.showAudit(0, "")), host);
        }
        Ui.gap(content, host, 6);
        Ui.add(content, Ui.button(host, "Сменить пароль", () -> host.showPasswordChange(false)), host);
        Ui.add(content, Ui.button(host, "Выйти", host::logout), host);
    }

    private MaterialCardView homeAction(String title, String subtitle, Runnable action) {
        MaterialCardView card = Ui.card(host);
        card.setClickable(true);
        card.setFocusable(true);
        LinearLayout row = Ui.horizontal(host);
        row.setPadding(Ui.dp(host, 14), Ui.dp(host, 10), Ui.dp(host, 14), Ui.dp(host, 10));
        LinearLayout labels = Ui.vertical(host);
        Ui.add(labels, Ui.heading(host, title), host);
        Ui.add(labels, Ui.text(host, subtitle, 13), host);
        row.addView(labels, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView arrow = Ui.heading(host, "›");
        arrow.setTextSize(26);
        arrow.setTextColor(0xff315f8c);
        Ui.addWrap(row, arrow, host);
        card.addView(row);
        card.setOnClickListener(view -> action.run());
        return card;
    }

    void showAnalytics() {
        LinearLayout content = host.page("Аналитика", host::showHome, true);
        Ui.add(content, Ui.text(host, "Загрузка показателей…", 15), host);
        host.execute(host.api.analytics(), data -> {
            content.removeAllViews();
            if (data == null) {
                Ui.add(content, Ui.text(host, "Backend вернул пустую сводку.", 14), host);
                return;
            }
            LinearLayout metrics = Ui.vertical(host);
            LinearLayout firstRow = Ui.horizontal(host);
            addMetric(firstRow, "Всего заявлений", Long.toString(data.total));
            addMetric(firstRow, "Активные", Long.toString(data.active));
            Ui.add(metrics, firstRow, host);
            LinearLayout secondRow = Ui.horizontal(host);
            addMetric(secondRow, "В архиве", Long.toString(data.archived));
            addMetric(secondRow, "С медотметкой", Long.toString(data.withMedicalNote));
            Ui.add(metrics, secondRow, host);
            LinearLayout thirdRow = Ui.horizontal(host);
            addMetric(thirdRow, "Средний приоритет",
                    String.format(Locale.ROOT, "%.1f", data.averagePriority));
            Ui.add(metrics, thirdRow, host);
            Ui.add(content, metrics, host);
            addMap(content, "По группам", data.byGroup);
            addMap(content, "По статусам", data.byStatus);
            addMap(content, "По уровню приоритета (низкий/средний/высокий)", data.byPriorityBucket);
            Ui.gap(content, host, 4);
            MaterialCardView forecastCard = Ui.card(host);
            LinearLayout forecastPanel = Ui.vertical(host);
            forecastPanel.setPadding(Ui.dp(host, 16), Ui.dp(host, 12),
                    Ui.dp(host, 16), Ui.dp(host, 12));
            forecastCard.addView(forecastPanel);
            Ui.add(content, forecastCard, host);
            loadForecast(forecastPanel);
        });
    }

    private void addMetric(LinearLayout row, String label, String value) {
        MaterialCardView card = Ui.card(host);
        LinearLayout content = Ui.vertical(host);
        content.setPadding(Ui.dp(host, 14), Ui.dp(host, 10), Ui.dp(host, 14), Ui.dp(host, 10));
        Ui.add(content, Ui.text(host, label, 13), host);
        TextView amount = Ui.heading(host, value);
        amount.setTextSize(25);
        amount.setTextColor(0xff315f8c);
        Ui.add(content, amount, host);
        card.addView(content);
        Ui.addWeighted(row, card, host);
    }

    private void loadForecast(LinearLayout content) {
        content.removeAllViews();
        Ui.add(content, Ui.heading(host, "Нейросетевой прогноз"), host);
        Ui.add(content, Ui.text(host, "Загрузка прогноза…", 14), host);
        host.execute(host.api.forecast(), forecast -> {
            content.removeAllViews();
            if (forecast == null) {
                Ui.add(content, Ui.text(host, "Backend вернул пустой прогноз.", 14), host);
                return;
            }
            String message = forecastMessage(forecast);
            if (!EnrollmentPresentation.isBlank(message)) {
                Ui.add(content, Ui.text(host, message, 14), host);
            }
            Ui.add(content, Ui.text(host, "Завершённых активных месяцев: " + forecast.activeMonths
                    + " · требуется: " + forecast.requiredMonths
                    + " · заявлений минимум: " + forecast.requiredRecords, 13), host);
            if (forecast.result != null) {
                Ui.add(content, Ui.text(host, String.format(Locale.ROOT,
                        "MAE модели: %.1f · сезонный ориентир: %.1f",
                        forecast.result.mae, forecast.result.baselineMae), 14), host);
            }
            Spinner historyPeriod = Ui.spinner(host,
                    new String[]{"12 месяцев", "24 месяца", "36 месяцев", "Вся история"});
            historyPeriod.setSelection(3);
            HorizontalScrollView chartScroll = new HorizontalScrollView(host);
            chartScroll.setHorizontalScrollBarEnabled(true);
            ForecastChartView chart = new ForecastChartView(host);
            TextView pointHint = Ui.text(host,
                    "Нажмите на точку графика, чтобы увидеть значение.", 13);
            chart.setData(forecast, 120);
            chart.setListener(pointHint::setText);
            chartScroll.addView(chart, new HorizontalScrollView.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            historyPeriod.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
                @Override
                public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                    int months = position == 3 ? 120 : new int[]{12, 24, 36}[position];
                    chart.setData(forecast, months);
                }

                @Override
                public void onNothingSelected(AdapterView<?> parent) {}
            });
            LinearLayout chartOptions = Ui.horizontal(host);
            Ui.addWeighted(chartOptions, Ui.text(host, "Показать историю", 13), host);
            Ui.addWrap(chartOptions, historyPeriod, host);
            Ui.add(content, chartOptions, host);
            Ui.add(content, chartScroll, host);
            Ui.add(content, pointHint, host);
            LinearLayout legend = Ui.horizontal(host);
            Ui.addWeighted(legend, chartLegendItem(0xff337aa8, "История"), host);
            Ui.addWeighted(legend, chartLegendItem(0xffdd9b47, "Проверка"), host);
            Ui.addWeighted(legend, chartLegendItem(0xffb95d72, "Прогноз DJL"), host);
            Ui.add(content, legend, host);
            if (forecast.result != null) {
                for (Models.ForecastPoint point : forecast.result.forecast) {
                    Ui.add(content, Ui.text(host, point.month + ": " + point.count + " заявлений", 14), host);
                }
            }
            if (forecast.canTrain && !"training".equals(forecast.state) && !"ready".equals(forecast.state)) {
                Ui.add(content, Ui.button(host, "Обучить модель",
                        () -> host.execute(host.api.trainForecast(), updated -> refreshForecast(content))), host);
            } else if ("training".equals(forecast.state)) {
                host.handler.postDelayed(() -> refreshForecast(content), 2500);
            }
        });
    }

    private void refreshForecast(LinearLayout content) {
        if (!content.isAttachedToWindow()) return;
        loadForecast(content);
    }

    private String forecastMessage(Models.ForecastSummary forecast) {
        if ("ready".equals(forecast.state)) return "";
        String message = forecast.message == null ? "" : forecast.message;
        String trainingNotice = "Учебные данные: прогноз демонстрирует работу модели и не отражает реальный спрос. ";
        if (message.startsWith(trainingNotice)) {
            message = message.substring(trainingNotice.length());
        }
        return message;
    }

    private TextView chartLegendItem(int color, String label) {
        TextView item = Ui.text(host, "●  " + label, 12);
        item.setTextColor(color);
        return item;
    }

    private void addMap(LinearLayout content, String title, Map<?, Long> values) {
        MaterialCardView card = Ui.card(host);
        LinearLayout section = Ui.vertical(host);
        section.setPadding(Ui.dp(host, 16), Ui.dp(host, 10), Ui.dp(host, 16), Ui.dp(host, 10));
        Ui.add(section, Ui.heading(host, title), host);
        if (values == null || values.isEmpty()) {
            Ui.add(section, Ui.text(host, "Пока нет данных", 14), host);
        } else {
            for (Map.Entry<?, Long> entry : values.entrySet()) {
                LinearLayout line = Ui.horizontal(host);
                Ui.addWeighted(line, Ui.text(host, String.valueOf(entry.getKey()), 14), host);
                TextView count = Ui.heading(host, Long.toString(entry.getValue()));
                count.setTextSize(15);
                Ui.addWrap(line, count, host);
                Ui.add(section, line, host);
            }
        }
        card.addView(section);
        Ui.add(content, card, host);
    }
}
