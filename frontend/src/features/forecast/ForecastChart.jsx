import { useState } from "react";
export function monthLabel(value, short = false) {
  return new Intl.DateTimeFormat("ru-RU", {
    month: short ? "short" : "long",
    year: "numeric",
    timeZone: "UTC",
  }).format(new Date(`${value}-01T00:00:00Z`));
}
export default function ForecastChart({ summary, period }) {
  const [hint, setHint] = useState(
    "Наведите на точку или нажмите на неё, чтобы посмотреть значение.",
  );
  const history = summary.history.slice(-period),
    future = summary.result?.forecast || [];
  if (!history.length)
    return (
      <p className="empty">
        Для графика нужны заявления за завершённые месяцы.
      </p>
    );
  const months = [
    ...history,
    { month: summary.currentMonth, count: summary.currentCount },
    ...future,
  ];
  const width = 900,
    height = 350,
    left = 45,
    top = 45,
    bottom = 65,
    plot = height - top - bottom;
  const step = (width - left - 25) / months.length;
  const max = Math.max(
    1,
    ...months.map((p) => p.count),
    ...(summary.result?.validation || []).map((p) => p.predicted),
  );
  const tick = Math.max(1, Math.ceil(max / 4)),
    x = (i) => left + step * (i + 0.5),
    y = (n) => top + plot * (1 - n / (tick * 4));
  const line = (points) =>
    points
      .map((p, i) => `${i ? "L" : "M"} ${x(p.index)} ${y(p.count)}`)
      .join(" ");
  const validation = new Map(
    (summary.result?.validation || []).map((p) => [p.month, p.predicted]),
  );
  const checks = history.flatMap((p, index) =>
    validation.has(p.month) ? [{ index, count: validation.get(p.month) }] : [],
  );
  const labelStep = Math.max(1, Math.ceil(months.length / 8));
  function point(p, index, forecast = false) {
    const text = `${monthLabel(p.month)}: ${forecast ? "прогноз " : ""}${p.count} заявлений${index === history.length ? " — неполный месяц" : ""}`;
    return (
      <g key={p.month}>
        <circle
          cx={x(index)}
          cy={y(p.count)}
          r={forecast ? 4.5 : 3}
          className={forecast ? "chart-future-dot" : "chart-dot"}
          tabIndex={0}
          aria-label={text}
          onFocus={() => setHint(text)}
          onPointerEnter={() => setHint(text)}
          onClick={() => setHint(text)}
        >
          <title>{text}</title>
        </circle>
        {forecast && p.count > 0 && (
          <text
            x={x(index)}
            y={y(p.count) - 12}
            textAnchor="middle"
            className="chart-value"
          >
            {p.count}
          </text>
        )}
      </g>
    );
  }
  return (
    <>
      <div className="forecast-chart">
        <svg
          viewBox={`0 0 ${width} ${height}`}
          role="img"
          aria-label="История заявлений и прогноз на 6 месяцев"
        >
          {future.length > 0 && (
            <rect
              x={left + step * (history.length + 1)}
              y={15}
              width={step * future.length}
              height={plot + 30}
              rx={8}
              fill="#fff7e9"
            />
          )}
          {[0, 1, 2, 3, 4].map((i) => (
            <g key={i}>
              <line
                x1={left}
                x2={width - 25}
                y1={y(i * tick)}
                y2={y(i * tick)}
                className="chart-grid"
              />
              {i > 0 && (
                <text
                  x={left - 12}
                  y={y(i * tick) + 4}
                  textAnchor="end"
                  className="chart-label"
                >
                  {i * tick}
                </text>
              )}
            </g>
          ))}
          <path
            d={line(history.map((p, index) => ({ ...p, index })))}
            className="chart-actual"
          />
          {checks.length > 1 && (
            <path d={line(checks)} className="chart-validation" />
          )}
          <line
            x1={x(history.length)}
            x2={x(history.length)}
            y1={top}
            y2={y(0)}
            className="chart-validation"
          />
          {[...history, months[history.length]].map((p, i) => point(p, i))}
          {future.length > 0 && (
            <path
              d={line(
                future.map((p, i) => ({ ...p, index: history.length + 1 + i })),
              )}
              className="chart-future"
            />
          )}
          {future.map((p, i) => point(p, history.length + 1 + i, true))}
          {months.map((p, i) => {
            const last = months.length - 1;
            if (i !== last && (i % labelStep !== 0 || last - i < labelStep / 2))
              return null;
            return (
              <text
                key={p.month}
                x={x(i)}
                y={height - 30}
                textAnchor="middle"
                className="chart-label"
              >
                {monthLabel(p.month, true)}
              </text>
            );
          })}
        </svg>
      </div>
      <p className="forecast-hover" aria-live="polite">
        {hint}
      </p>
      <div className="forecast-legend">
        <span>
          <i className="legend-history" />
          История
        </span>
        <span>
          <i className="legend-validation" />
          Проверка модели
        </span>
        <span>
          <i className="legend-future" />
          Прогноз DJL
        </span>
      </div>
    </>
  );
}
