package ru.mirea.kindergarten.android.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.MotionEvent;
import android.view.View;

import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import ru.mirea.kindergarten.android.model.Models;

final class ForecastChartView extends View {
    interface Listener {
        void onPointSelected(String message);
    }

    private static final int GRID = 0xffe4eaf0;
    private static final int TEXT = 0xff63717e;
    private static final int HISTORY = 0xff337aa8;
    private static final int VALIDATION = 0xffdd9b47;
    private static final int FORECAST = 0xffb95d72;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<Models.ForecastPoint> history = new ArrayList<>();
    private final List<Models.ForecastPoint> future = new ArrayList<>();
    private final Map<String, Long> validation = new HashMap<>();
    private final DateTimeFormatter shortMonth = DateTimeFormatter.ofPattern("MMM yy", Locale.forLanguageTag("ru-RU"));
    private final DateTimeFormatter fullMonth = DateTimeFormatter.ofPattern("LLLL yyyy", Locale.forLanguageTag("ru-RU"));
    private Listener listener;
    private String currentMonth;
    private long currentCount;
    private int pointCount;
    private int selectedIndex = -1;

    ForecastChartView(Context context) {
        super(context);
        setClickable(true);
        setContentDescription("График истории и прогноза заявлений");
    }

    void setListener(Listener value) {
        listener = value;
    }

    void setData(Models.ForecastSummary summary, int historyMonths) {
        history.clear();
        future.clear();
        validation.clear();
        currentMonth = summary.currentMonth;
        currentCount = summary.currentCount;
        if (summary.history != null) {
            int start = historyMonths <= 0 ? 0 : Math.max(0, summary.history.size() - historyMonths);
            history.addAll(summary.history.subList(start, summary.history.size()));
        }
        if (summary.result != null) {
            if (summary.result.forecast != null) future.addAll(summary.result.forecast);
            if (summary.result.validation != null) {
                for (Models.ForecastValidation point : summary.result.validation) {
                    validation.put(point.month, point.predicted);
                }
            }
        }
        pointCount = history.isEmpty() ? 0 : history.size() + 1 + future.size();
        requestLayout();
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        float density = getResources().getDisplayMetrics().density;
        int desiredWidth = Math.round(Math.max(720, pointCount * 54 + 64) * density);
        int desiredHeight = Math.round(250 * density);
        setMeasuredDimension(resolveSize(desiredWidth, widthMeasureSpec),
                resolveSize(desiredHeight, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float density = getResources().getDisplayMetrics().density;
        float left = 44 * density;
        float right = getWidth() - 12 * density;
        float top = 18 * density;
        float bottom = getHeight() - 44 * density;
        if (pointCount == 0) {
            drawText(canvas, "Для графика пока нет данных", left, top + 24 * density, TEXT, 13 * density);
            return;
        }
        float plotWidth = right - left;
        float plotHeight = bottom - top;
        long max = Math.max(1, currentCount);
        for (Models.ForecastPoint point : history) max = Math.max(max, point.count);
        for (Models.ForecastPoint point : future) max = Math.max(max, point.count);
        for (long value : validation.values()) max = Math.max(max, value);
        long tick = Math.max(1, (long) Math.ceil(max / 4.0));
        long axisMax = tick * 4;
        float step = pointCount <= 1 ? 0 : plotWidth / (pointCount - 1);
        float[] xs = new float[pointCount];
        for (int i = 0; i < pointCount; i++) xs[i] = left + step * i;

        if (!future.isEmpty()) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x24e3a65b);
            float startX = xs[Math.min(history.size() + 1, pointCount - 1)] - step / 2;
            canvas.drawRoundRect(startX, top, right, bottom, 8 * density, 8 * density, paint);
        }

        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1 * density);
        paint.setPathEffect(null);
        for (int i = 0; i <= 4; i++) {
            float y = y(i * tick, axisMax, top, plotHeight);
            paint.setColor(GRID);
            canvas.drawLine(left, y, right, y, paint);
            if (i > 0) drawText(canvas, Long.toString(i * tick), left - 8 * density,
                    y + 4 * density, TEXT, 10 * density, Paint.Align.RIGHT);
        }

        drawSeries(canvas, history, 0, xs, top, plotHeight, axisMax, HISTORY, false, density);
        Models.ForecastPoint current = new Models.ForecastPoint();
        current.month = currentMonth;
        current.count = currentCount;
        drawPoint(canvas, current, history.size(), xs, top, plotHeight, axisMax, HISTORY, density);
        drawValidation(canvas, xs, top, plotHeight, axisMax, density);
        if (history.size() < pointCount) {
            float currentX = xs[history.size()];
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(1.5f * density);
            paint.setColor(VALIDATION);
            paint.setPathEffect(new DashPathEffect(new float[]{4 * density, 4 * density}, 0));
            canvas.drawLine(currentX, top, currentX, bottom, paint);
            paint.setPathEffect(null);
        }
        drawSeries(canvas, future, history.size() + 1, xs, top, plotHeight, axisMax, FORECAST, true, density);
        drawMonthLabels(canvas, xs, bottom, density);
    }

    private void drawSeries(Canvas canvas, List<Models.ForecastPoint> points, int offset,
                            float[] xs, float top, float plotHeight,
                            long axisMax, int color, boolean dashed, float density) {
        if (points.isEmpty()) return;
        Path path = new Path();
        for (int i = 0; i < points.size(); i++) {
            float x = xs[offset + i];
            float y = y(points.get(i).count, axisMax, top, plotHeight);
            if (i == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.5f * density);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(color);
        paint.setPathEffect(dashed ? new DashPathEffect(new float[]{7 * density, 5 * density}, 0) : null);
        canvas.drawPath(path, paint);
        paint.setPathEffect(null);
        for (int i = 0; i < points.size(); i++) {
            drawPoint(canvas, points.get(i), offset + i, xs, top, plotHeight, axisMax, color, density);
        }
    }

    private void drawValidation(Canvas canvas, float[] xs, float top,
                                float plotHeight, long axisMax, float density) {
        Path path = new Path();
        int count = 0;
        for (int i = 0; i < history.size(); i++) {
            Long value = validation.get(history.get(i).month);
            if (value == null) continue;
            float x = xs[i];
            float y = y(value, axisMax, top, plotHeight);
            if (count++ == 0) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        if (count < 2) return;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2 * density);
        paint.setColor(VALIDATION);
        paint.setPathEffect(new DashPathEffect(new float[]{5 * density, 4 * density}, 0));
        canvas.drawPath(path, paint);
        paint.setPathEffect(null);
    }

    private void drawPoint(Canvas canvas, Models.ForecastPoint point, int index, float[] xs,
                           float top, float plotHeight, long axisMax, int color, float density) {
        if (point.month == null || index >= xs.length) return;
        float x = xs[index];
        float y = y(point.count, axisMax, top, plotHeight);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        canvas.drawCircle(x, y, (index >= history.size() + 1 ? 4 : 3) * density, paint);
        if (index >= history.size() + 1 && point.count > 0) {
            drawText(canvas, Long.toString(point.count), x, y - 9 * density, color, 11 * density, Paint.Align.CENTER);
        }
    }

    private void drawMonthLabels(Canvas canvas, float[] xs, float bottom, float density) {
        int labelStep = Math.max(1, (pointCount + 7) / 8);
        for (int i = 0; i < pointCount; i++) {
            if (i != pointCount - 1 && i % labelStep != 0) continue;
            String month = monthAt(i);
            if (month == null) continue;
            drawText(canvas, formatMonth(month, true), xs[i], bottom + 20 * density,
                    TEXT, 10 * density, Paint.Align.CENTER);
        }
    }

    private String monthAt(int index) {
        if (index < history.size()) return history.get(index).month;
        if (index == history.size()) return currentMonth;
        int futureIndex = index - history.size() - 1;
        return futureIndex >= 0 && futureIndex < future.size() ? future.get(futureIndex).month : null;
    }

    private static float y(long value, long axisMax, float top, float plotHeight) {
        return top + plotHeight * (1f - (float) value / axisMax);
    }

    private void drawText(Canvas canvas, String text, float x, float y, int color, float size) {
        drawText(canvas, text, x, y, color, size, Paint.Align.LEFT);
    }

    private void drawText(Canvas canvas, String text, float x, float y, int color, float size, Paint.Align align) {
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        paint.setTextSize(size);
        paint.setTextAlign(align);
        canvas.drawText(text, x, y, paint);
    }

    private String formatMonth(String value, boolean shortValue) {
        try {
            return YearMonth.parse(value).format(shortValue ? shortMonth : fullMonth);
        } catch (DateTimeParseException ignored) {
            return value;
        }
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getAction() != MotionEvent.ACTION_UP || pointCount == 0) return true;
        float left = 44 * getResources().getDisplayMetrics().density;
        float right = getWidth() - 12 * getResources().getDisplayMetrics().density;
        float step = pointCount <= 1 ? 0 : (right - left) / (pointCount - 1);
        int selectedIndex = step == 0 ? 0 : Math.max(0, Math.min(pointCount - 1,
                Math.round((event.getX() - left) / step)));
        String month = monthAt(selectedIndex);
        Long count = countAt(selectedIndex);
        if (listener != null && month != null && count != null) {
            listener.onPointSelected(formatMonth(month, false) + ": " + count + " заявлений"
                    + (selectedIndex == history.size() ? " · текущий месяц" : "")
                    + (selectedIndex > history.size() ? " · прогноз DJL" : ""));
        }
        performClick();
        return true;
    }

    private Long countAt(int index) {
        if (index < history.size()) return history.get(index).count;
        if (index == history.size()) return currentCount;
        int futureIndex = index - history.size() - 1;
        return futureIndex >= 0 && futureIndex < future.size() ? future.get(futureIndex).count : null;
    }

    @Override
    public boolean performClick() {
        super.performClick();
        return true;
    }
}
