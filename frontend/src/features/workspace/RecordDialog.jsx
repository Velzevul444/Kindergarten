import { useEffect, useRef, useState } from "react";
import { request } from "../../api/client";
import { STATUSES } from "./constants";
export default function RecordDialog({
  type,
  record,
  parents,
  onClose,
  onSaved,
}) {
  const ref = useRef(null),
    [busy, setBusy] = useState(false),
    [error, setError] = useState("");
  const isParent = type === "parents";
  useEffect(() => {
    const dialog = ref.current;
    dialog.showModal();
    return () => dialog.close();
  }, []);
  async function submit(e) {
    e.preventDefault();
    const values = Object.fromEntries(new FormData(e.currentTarget));
    if (!isParent) values.parentId = Number(values.parentId);
    setBusy(true);
    setError("");
    try {
      const saved = await request(
        `/workspace/${type}${record ? "/" + record.id : ""}`,
        { method: record ? "PUT" : "POST", body: values },
      );
      onSaved(saved, !record && !isParent);
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }
  return (
    <dialog
      ref={ref}
      onCancel={(e) => {
        e.preventDefault();
        if (!busy) onClose();
      }}
      aria-labelledby="record-title"
    >
      <form onSubmit={submit}>
        <div className="dialog-heading">
          <h2 id="record-title">
            {record
              ? "Изменить"
              : isParent
                ? "Новый родитель"
                : "Новое заявление"}
          </h2>
          <button
            className="icon-button"
            type="button"
            aria-label="Закрыть"
            disabled={busy}
            onClick={onClose}
          >
            ×
          </button>
        </div>
        {isParent ? (
          <>
            <label>
              ФИО
              <input
                name="name"
                defaultValue={record?.name || ""}
                required
                maxLength={100}
              />
            </label>
            <label>
              Электронная почта
              <input
                name="email"
                type="email"
                defaultValue={record?.email || ""}
                required
                maxLength={150}
              />
            </label>
            <label>
              Телефон
              <input
                name="phone"
                defaultValue={record?.phone || ""}
                required
                maxLength={30}
              />
            </label>
          </>
        ) : (
          <>
            <label>
              ФИО ребёнка
              <input
                name="childName"
                defaultValue={record?.childName || ""}
                required
                maxLength={100}
              />
            </label>
            <label>
              Родитель
              <select
                name="parentId"
                defaultValue={record?.parentId || ""}
                required
              >
                <option value="" disabled>
                  Выберите родителя
                </option>
                {parents.map((p) => (
                  <option key={p.id} value={p.id}>
                    {p.name} — {p.email}
                  </option>
                ))}
              </select>
            </label>
            <label>
              Дата заявления
              <input
                type="date"
                name="createdAt"
                defaultValue={
                  record?.createdAt ||
                  [
                    new Date().getFullYear(),
                    String(new Date().getMonth() + 1).padStart(2, "0"),
                    String(new Date().getDate()).padStart(2, "0"),
                  ].join("-")
                }
                required
              />
            </label>
            <label>
              Статус
              <select name="status" defaultValue={record?.status || "New"}>
                {Object.entries(STATUSES).map(([value, label]) => (
                  <option key={value} value={value}>
                    {label}
                  </option>
                ))}
              </select>
            </label>
            {!parents.length && <p>Сначала добавьте родителя.</p>}
          </>
        )}
        <p role="alert">{error}</p>
        <div className="dialog-actions">
          <button
            type="button"
            className="button button-outline"
            onClick={onClose}
            disabled={busy}
          >
            Отмена
          </button>
          <button
            className="button button-primary"
            disabled={busy || (!isParent && !parents.length)}
          >
            {busy ? "Сохраняем…" : "Сохранить"}
          </button>
        </div>
      </form>
    </dialog>
  );
}
