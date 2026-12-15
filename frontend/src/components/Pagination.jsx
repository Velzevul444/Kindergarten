export default function Pagination({ page, total, size = 25, onChange }) {
  const pages = Math.max(1, Math.ceil(total / size));
  return (
    <nav className="pagination" aria-label="Страницы таблицы">
      <span>
        Записей: {total} · Страница {page} из {pages}
      </span>
      <button
        className="button button-outline"
        disabled={page <= 1}
        onClick={() => onChange(page - 1)}
      >
        Назад
      </button>
      <button
        className="button button-outline"
        disabled={page >= pages}
        onClick={() => onChange(page + 1)}
      >
        Далее
      </button>
    </nav>
  );
}
