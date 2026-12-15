export const STATUSES = {
  New: "Новое",
  Review: "На рассмотрении",
  Approved: "Одобрено",
  Rejected: "Отклонено",
  Enrolled: "Зачислено",
  Cancelled: "Отменено",
};
export const PAYMENT_STATUSES = {
  succeeded: "Оплачено",
  pending: "Ожидает оплаты",
  canceled: "Счёт закрыт",
  refunded: "Возврат",
  refunding: "Оформляется возврат",
};
export function exportEnrollments(items) {
  const rows = [
    ["ID", "Ребёнок", "ID родителя", "Дата", "Статус"],
    ...items.map((i) => [
      i.id,
      i.childName,
      i.parentId,
      i.createdAt,
      STATUSES[i.status],
    ]),
  ];
  // Protect exported text from spreadsheet formula execution.
  const cell = (v) => {
    let s = String(v ?? "");
    if (/^[=+@\-]/.test(s)) s = "'" + s;
    return '"' + s.replaceAll('"', '""') + '"';
  };
  const url = URL.createObjectURL(
    new Blob(["\ufeff", rows.map((r) => r.map(cell).join(";")).join("\r\n")], {
      type: "text/csv;charset=utf-8",
    }),
  );
  const link = document.createElement("a");
  link.href = url;
  link.download = "enrollments.csv";
  link.click();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
