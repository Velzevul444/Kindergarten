export function checkoutUrl(value) {
  const url = new URL(value);
  const web =
    url.protocol === "https:" &&
    ["bybit.com", "www.bybit.com"].includes(url.hostname);
  const app =
    url.protocol === "bybitapp:" &&
    url.hostname === "open" &&
    url.pathname === "/route";
  if ((!web && !app) || url.username || url.password)
    throw new Error("Сервер вернул некорректный адрес оплаты.");
  return url.href;
}
