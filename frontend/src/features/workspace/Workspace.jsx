import { useEffect, useMemo, useState } from "react";
import { request, logout } from "../../api/client";
import Brand from "../../components/Brand";
import Pagination from "../../components/Pagination";
import RecordDialog from "./RecordDialog";
import ForecastPanel from "../forecast/ForecastPanel";
import { STATUSES, PAYMENT_STATUSES, exportEnrollments } from "./constants";
const EMPTY_FILTERS = { q: "", status: "", dateFrom: "", dateTo: "", year: "" };
export default function Workspace({ user }) {
  const [tab, setTab] = useState("enrollments"),
    [parents, setParents] = useState([]),
    [items, setItems] = useState([]);
  const [filters, setFilters] = useState(EMPTY_FILTERS),
    [search, setSearch] = useState(""),
    [page, setPage] = useState(1);
  const [revision, setRevision] = useState(0),
    [dialog, setDialog] = useState(null),
    [error, setError] = useState(""),
    [busy, setBusy] = useState(false),
    [loading, setLoading] = useState(true);
  const [notice, setNotice] = useState("");
  useEffect(() => {
    let active = true;
    request("/workspace/parents")
      .then((v) => {
        if (active) setParents(v);
      })
      .catch((e) => {
        if (active) setError(e.message);
      });
    return () => {
      active = false;
    };
  }, [revision]);
  useEffect(() => {
    let active = true;
    const controller = new AbortController();
    setLoading(true);
    const timer = setTimeout(() => {
      const params = new URLSearchParams(
        Object.entries(filters).filter(([k, v]) => k !== "year" && v),
      );
      request(`/workspace/enrollments?${params}`, { signal: controller.signal })
        .then((v) => {
          if (active) {
            setItems(v);
            setError("");
          }
        })
        .catch((e) => {
          if (active && e.name !== "AbortError") setError(e.message);
        })
        .finally(() => {
          if (active) setLoading(false);
        });
    }, 200);
    return () => {
      active = false;
      clearTimeout(timer);
      controller.abort();
    };
  }, [filters, revision]);
  useEffect(() => {
    const params = new URLSearchParams(location.search);
    if (params.has("checkoutPreview")) {
      setNotice("Предпросмотр завершён: деньги не списаны.");
      params.delete("checkoutPreview");
      history.replaceState(null, "", `/${params.size ? "?" + params : ""}`);
    }
    const payment = params.get("payment");
    if (payment) {
      let active = true;
      request(`/workspace/payments/${encodeURIComponent(payment)}`)
        .then((p) => {
          if (active) {
            setNotice(
              p.status === "succeeded"
                ? "Оплата подтверждена."
                : "Платёж пока не подтверждён.",
            );
            setRevision((v) => v + 1);
            params.delete("payment");
            history.replaceState(
              null,
              "",
              `/${params.size ? "?" + params : ""}`,
            );
          }
        })
        .catch((e) => {
          if (active) setError(e.message);
        });
      return () => {
        active = false;
      };
    }
  }, []);
  const parentMap = useMemo(
    () => new Map(parents.map((p) => [p.id, p.name])),
    [parents],
  );
  const filteredParents = parents.filter((p) =>
    `${p.name} ${p.email} ${p.phone}`
      .toLowerCase()
      .includes(search.toLowerCase()),
  );
  const rows = tab === "parents" ? filteredParents : items;
  const actualPage = Math.min(page, Math.max(1, Math.ceil(rows.length / 25)));
  const visible = rows.slice((actualPage - 1) * 25, actualPage * 25);
  const years = Array.from(
    { length: Math.max(1, new Date().getFullYear() - 2023 + 1) },
    (_, i) => 2023 + i,
  );
  function filter(name, value) {
    setPage(1);
    setFilters((f) => ({
      ...f,
      [name]: value,
      ...(["dateFrom", "dateTo"].includes(name) ? { year: "" } : {}),
    }));
  }
  async function remove(row) {
    if (
      !window.confirm(
        `Удалить ${tab === "parents" ? "родителя " + row.name : "заявление " + row.childName}?`,
      )
    )
      return;
    setBusy(true);
    try {
      await request(`/workspace/${tab}/${row.id}`, { method: "DELETE" });
      setRevision((v) => v + 1);
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }
  function saved(record, startPayment) {
    setDialog(null);
    setRevision((v) => v + 1);
    setNotice("Данные сохранены.");
    if (startPayment) location.assign(`/checkout.html?enrollment=${record.id}`);
  }
  return (
    <div className="workspace">
      <header className="topbar">
        <Brand />
        <span className="topbar-context">Личный кабинет / Обзор</span>
        <div className="top-actions">
          <span className="muted">{user.name || user.email}</span>
          <button
            className="button button-outline"
            onClick={() => logout().catch((e) => setError(e.message))}
          >
            Выйти
          </button>
        </div>
      </header>
      <aside className="sidebar">
        <p className="sidebar-label">УПРАВЛЕНИЕ</p>
        <nav className="tabs" aria-label="Разделы">
          {[
            ["enrollments", "Заявления", "▤"],
            ["parents", "Родители", "♧"],
          ].map(([key, label, icon]) => (
            <button
              key={key}
              className={`tab ${tab === key ? "active" : ""}`}
              onClick={() => {
                setTab(key);
                setPage(1);
              }}
            >
              <span>{icon}</span>
              {label}
            </button>
          ))}
        </nav>
        <div className="sidebar-note">
          <strong>Место для роста</strong>
          <p>Забота о детях начинается с простых вещей.</p>
        </div>
      </aside>
      <main className="workspace-content">
        <div className="page-heading">
          <div>
            <p className="eyebrow">РАБОЧЕЕ ПРОСТРАНСТВО</p>
            <h1>{tab === "parents" ? "Родители" : "Заявления"}</h1>
            <p className="page-description">
              {tab === "parents"
                ? "Контакты и данные родителей всегда под рукой."
                : "Приём в детский сад: от первого заявления до зачисления."}
            </p>
          </div>
          <button
            className="button button-primary"
            onClick={() => setDialog({ type: tab, record: null })}
          >
            ＋ {tab === "parents" ? "Добавить родителя" : "Новое заявление"}
          </button>
        </div>
        {error && (
          <p role="alert" className="session-banner">
            {error}{" "}
            <button onClick={() => setRevision((v) => v + 1)}>
              Повторить загрузку
            </button>
          </p>
        )}
        {notice && (
          <p role="status" className="notice">
            {notice}
            <button className="text-action" onClick={() => setNotice("")}>
              Скрыть
            </button>
          </p>
        )}
        {tab === "enrollments" ? (
          <>
            <div className="stats">
              {[
                ["Всего заявлений", items.length],
                [
                  "На рассмотрении",
                  items.filter((i) => i.status === "Review").length,
                ],
                [
                  "Зачислено",
                  items.filter((i) => i.status === "Enrolled").length,
                ],
              ].map(([label, count]) => (
                <div className="stat" key={label}>
                  <span>{label}</span>
                  <strong>{count}</strong>
                  <small>По выбранным фильтрам</small>
                </div>
              ))}
            </div>
            <ForecastPanel revision={revision} />
            <div className="filters">
              <label className="search">
                Поиск
                <input
                  type="search"
                  placeholder="Ребёнок, ID родителя, дата"
                  value={filters.q}
                  onChange={(e) => filter("q", e.target.value)}
                />
              </label>
              <label>
                Статус
                <select
                  value={filters.status}
                  onChange={(e) => filter("status", e.target.value)}
                >
                  <option value="">Все статусы</option>
                  {Object.entries(STATUSES).map(([v, l]) => (
                    <option key={v} value={v}>
                      {l}
                    </option>
                  ))}
                </select>
              </label>
              <label>
                Год
                <select
                  value={filters.year}
                  onChange={(e) => {
                    const year = e.target.value;
                    setPage(1);
                    setFilters((f) => ({
                      ...f,
                      year,
                      dateFrom: year ? `${year}-01-01` : "",
                      dateTo: year ? `${year}-12-31` : "",
                    }));
                  }}
                >
                  <option value="">Все годы</option>
                  {years.map((y) => (
                    <option key={y}>{y}</option>
                  ))}
                </select>
              </label>
              <label>
                С даты
                <input
                  type="date"
                  value={filters.dateFrom}
                  onChange={(e) => filter("dateFrom", e.target.value)}
                />
              </label>
              <label>
                По дату
                <input
                  type="date"
                  value={filters.dateTo}
                  onChange={(e) => filter("dateTo", e.target.value)}
                />
              </label>
              <button
                className="button button-quiet"
                onClick={() => {
                  setFilters(EMPTY_FILTERS);
                  setPage(1);
                }}
              >
                Сбросить
              </button>
              <button
                className="button button-outline"
                disabled={loading}
                onClick={() => exportEnrollments(items)}
              >
                Экспорт CSV
              </button>
            </div>
          </>
        ) : (
          <div className="filters">
            <label className="search">
              Поиск родителей
              <input
                type="search"
                value={search}
                onChange={(e) => {
                  setSearch(e.target.value);
                  setPage(1);
                }}
                placeholder="ФИО, почта или телефон"
              />
            </label>
          </div>
        )}
        {loading && tab === "enrollments" && (
          <p role="status">Обновляем заявления…</p>
        )}
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                {(tab === "parents"
                  ? ["ID", "ФИО", "Почта", "Телефон", "Действия"]
                  : [
                      "ID",
                      "Ребёнок",
                      "Родитель",
                      "Дата",
                      "Статус",
                      "Оплата",
                      "Действия",
                    ]
                ).map((h) => (
                  <th key={h}>{h}</th>
                ))}
              </tr>
            </thead>
            <tbody>
              {visible.map((row) => (
                <tr key={row.id}>
                  <td>{row.id}</td>
                  {tab === "parents" ? (
                    <>
                      <td>{row.name}</td>
                      <td>{row.email}</td>
                      <td>{row.phone}</td>
                    </>
                  ) : (
                    <>
                      <td>{row.childName}</td>
                      <td>
                        {parentMap.get(row.parentId) || `№ ${row.parentId}`}
                      </td>
                      <td>{row.createdAt}</td>
                      <td>
                        <span
                          className={`status status-${row.status.toLowerCase()}`}
                        >
                          {STATUSES[row.status] || row.status}
                        </span>
                      </td>
                      <td>
                        {PAYMENT_STATUSES[row.paymentStatus] || "Не оплачено"}
                      </td>
                    </>
                  )}
                  <td className="row-actions">
                    {tab === "enrollments" &&
                      row.paymentStatus !== "succeeded" && (
                        <a
                          className="text-action"
                          href={`/checkout.html?enrollment=${row.id}`}
                        >
                          Оплатить через Bybit Pay
                        </a>
                      )}
                    <button
                      className="text-action"
                      onClick={() => setDialog({ type: tab, record: row })}
                    >
                      Изменить
                    </button>
                    <button
                      className="text-action danger"
                      disabled={busy}
                      onClick={() => remove(row)}
                    >
                      Удалить
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          {!rows.length && !loading && (
            <p className="empty">
              Записей нет. Измените фильтры или добавьте новую запись.
            </p>
          )}
        </div>
        <Pagination page={actualPage} total={rows.length} onChange={setPage} />
      </main>
      {dialog && (
        <RecordDialog
          {...dialog}
          parents={parents}
          onClose={() => setDialog(null)}
          onSaved={saved}
        />
      )}
    </div>
  );
}
