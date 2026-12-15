import { useEffect, useState } from "react";
import { request } from "../../api/client";
import ForecastChart, { monthLabel } from "./ForecastChart";
export default function ForecastPanel({ revision = 0 }) {
  const [summary, setSummary] = useState(null),
    [period, setPeriod] = useState(120),
    [error, setError] = useState(""),
    [busy, setBusy] = useState(false),
    [refresh, setRefresh] = useState(0);
  useEffect(() => {
    let active = true,
      timer;
    const controller = new AbortController();
    async function load() {
      try {
        const data = await request("/workspace/analytics", {
          signal: controller.signal,
        });
        if (!active) return;
        setSummary(data);
        setError("");
        if (data.state === "training") timer = setTimeout(load, 2000);
      } catch (e) {
        if (active && e.name !== "AbortError") setError(e.message);
      }
    }
    load();
    return () => {
      active = false;
      controller.abort();
      clearTimeout(timer);
    };
  }, [revision, refresh]);
  async function predict() {
    setBusy(true);
    setError("");
    try {
      const data = await request("/workspace/analytics/train", {
        method: "POST",
      });
      setSummary(data);
      setRefresh((v) => v + 1);
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }
  const stats = summary
    ? [
        ["Заявлений в базе", summary.total],
        ["За текущий месяц", summary.currentCount],
        ["Месяцев истории", summary.history.length],
      ]
    : [];
  if (summary?.result)
    stats.push(
      [
        "Прогноз на 6 месяцев",
        summary.result.forecast.reduce((a, p) => a + p.count, 0),
      ],
      ["Средняя ошибка DJL", summary.result.mae.toFixed(1)],
      ["Ошибка сезонного ориентира", summary.result.baselineMae.toFixed(1)],
    );
  return (
    <section className="forecast-card" aria-labelledby="forecast-title">
      <div className="forecast-heading">
        <div>
          <p className="eyebrow">АНАЛИТИКА</p>
          <h2 id="forecast-title">Заявления: история и прогноз</h2>
        </div>
        <button
          className="button button-outline"
          disabled={!summary?.canTrain || busy || summary?.state === "training"}
          onClick={predict}
        >
          {busy || summary?.state === "training"
            ? "Строим прогноз…"
            : "Прогнозировать"}
        </button>
      </div>
      {error && (
        <p role="alert" className="form-message">
          {error}{" "}
          <button
            className="text-action"
            onClick={() => setRefresh((v) => v + 1)}
          >
            Повторить
          </button>
        </p>
      )}
      <p role="status" className="forecast-message">
        {summary?.message || (!error ? "Загружаем аналитику…" : "")}
        {summary?.futureDated > 0 &&
          ` Исключено заявлений с будущей датой: ${summary.futureDated}.`}
      </p>
      <div className="forecast-stats">
        {stats.map(([label, value]) => (
          <div className="forecast-stat" key={label}>
            <span>{label}</span>
            <strong>{value}</strong>
          </div>
        ))}
      </div>
      {summary && (
        <>
          <div className="forecast-toolbar">
            <label>
              История
              <select
                value={period}
                onChange={(e) => setPeriod(Number(e.target.value))}
              >
                <option value={12}>12 месяцев</option>
                <option value={24}>24 месяца</option>
                <option value={36}>36 месяцев</option>
                <option value={120}>Вся история</option>
              </select>
            </label>
            <span>Прогноз на следующие 6 месяцев</span>
          </div>
          <ForecastChart summary={summary} period={period} />
          <p className="forecast-message">
            Текущий месяц отмечен вертикальной линией и не участвует в обучении.
            Ошибка — среднее отклонение в заявлениях за месяц; меньше — лучше.
          </p>
        </>
      )}
      {summary?.result && (
        <details>
          <summary>Прогноз по месяцам</summary>
          <table>
            <thead>
              <tr>
                <th>Месяц</th>
                <th>Ожидается заявлений</th>
              </tr>
            </thead>
            <tbody>
              {summary.result.forecast.map((p) => (
                <tr key={p.month}>
                  <td>{monthLabel(p.month)}</td>
                  <td>{p.count}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </details>
      )}
    </section>
  );
}
