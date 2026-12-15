import { useEffect, useState } from "react";
import { request } from "../../api/client";
import Brand from "../../components/Brand";
import { checkoutUrl } from "./checkoutUrl";
import "../../styles/checkout.css";
export default function Checkout() {
  const params = new URLSearchParams(location.search),
    id = params.get("enrollment"),
    key = `kindergarten.checkout.${id}`;
  const [settings, setSettings] = useState(null),
    [payment, setPayment] = useState(null),
    [busy, setBusy] = useState(false),
    [error, setError] = useState(""),
    [connection, setConnection] = useState("");
  useEffect(() => {
    let active = true;
    async function load() {
      try {
        if (!/^[1-9]\d*$/.test(id || ""))
          throw new Error("Заявление не выбрано. Откройте оплату из кабинета.");
        const [config, items] = await Promise.all([
          request("/workspace/payment-settings"),
          request("/workspace/enrollments"),
        ]);
        if (!items.some((i) => String(i.id) === id))
          throw new Error("Заявление не найдено.");
        const stored = sessionStorage.getItem(key);
        const value =
          stored && !config.preview
            ? await request(`/workspace/payments/${encodeURIComponent(stored)}`)
            : null;
        if (active) {
          setSettings(config);
          setPayment(value);
        }
      } catch (e) {
        if (active) setError(e.message);
      }
    }
    load();
    return () => {
      active = false;
    };
  }, [id, key]);
  const paid = payment?.status === "succeeded",
    pending = !payment || payment.status === "pending";
  async function run(action) {
    if (busy) return;
    setBusy(true);
    setError("");
    try {
      await action();
    } catch (e) {
      setError(e.message);
    } finally {
      setBusy(false);
    }
  }
  async function proceed() {
    await run(async () => {
      if (settings.preview) {
        location.assign(
          params.get("stage") === "provider"
            ? "/?checkoutPreview=returned"
            : `/checkout.html?enrollment=${id}&stage=provider`,
        );
        return;
      }
      let p = payment;
      if (!p) {
        let device = localStorage.getItem("kindergarten.device");
        if (!device) {
          device = crypto.randomUUID();
          localStorage.setItem("kindergarten.device", device);
        }
        p = await request(`/workspace/enrollments/${id}/payment`, {
          method: "POST",
          headers: { "X-Device-ID": device },
        });
        sessionStorage.setItem(key, p.id);
        setPayment(p);
      }
      if (p.status === "pending" && p.confirmationUrl)
        location.assign(checkoutUrl(p.confirmationUrl));
    });
  }
  async function check() {
    await run(async () => {
      const p = await request(
        `/workspace/payments/${encodeURIComponent(payment.id)}`,
      );
      setPayment(p);
      if (p.status !== "pending") sessionStorage.removeItem(key);
    });
  }
  async function test() {
    await run(async () => {
      setConnection("Проверяем связь с Bybit…");
      try {
        const result = await request("/workspace/bybit/connection-check");
        if (result.connected !== true || result.retCode !== 0)
          throw new Error("Подключение не подтверждено.");
        setConnection(
          "✓ Оплачено — тестовый режим. API Bybit ответил успешно. Деньги не списаны; заявление не оплачено.",
        );
      } catch (e) {
        setConnection("Связь не подтверждена: " + e.message);
      }
    });
  }
  const mode = settings
    ? settings.preview
      ? "ПРЕДПРОСМОТР · БЕЗ СПИСАНИЯ"
      : "РЕАЛЬНЫЙ ПЛАТЁЖ"
    : "Загрузка настроек";
  return (
    <div className="checkout-page">
      <header className="checkout-top">
        <Brand />
        <a className="back-link" href="/">
          ← Вернуться в кабинет
        </a>
      </header>
      <main className="payment-shell">
        <nav className="payment-steps" aria-label="Этапы оплаты">
          <span>01 Ваше заявление</span>
          <span className="current">02 Оплата</span>
          <span>03 Подтверждение</span>
        </nav>
        <div className="payment-grid">
          <section className="order-summary">
            <p className="eyebrow">ДЕТСКИЙ САД «МЕСТО САД»</p>
            <h1>
              Ещё один шаг.
              <br />И всё готово.
            </h1>
            <p>Проверьте детали перед переходом к оплате.</p>
            <div className="order-item">
              <strong>Заявление № {id || "—"}</strong>
            </div>
            <dl>
              <div>
                <dt>Способ оплаты</dt>
                <dd>Bybit Pay</dd>
              </div>
              <div>
                <dt>Валюта</dt>
                <dd>{payment?.currency || settings?.currency || "—"}</dd>
              </div>
            </dl>
            <div className="order-total">
              <span>К оплате</span>
              <strong>
                {payment?.amount || settings?.amount || "—"}{" "}
                {payment?.currency || settings?.currency}
              </strong>
            </div>
            <p className="order-note">
              Статус настоящего платежа обновляется после подтверждения
              платёжного сервиса.
            </p>
          </section>
          <section className="payment-card">
            <div className="provider-label">
              BYBIT <span>PAY</span>
            </div>
            <span className="mode-label">{mode}</span>
            <div className="payment-symbol">↗</div>
            <h2>
              {paid
                ? "Оплата подтверждена"
                : !pending
                  ? "Счёт закрыт"
                  : params.get("stage") === "provider"
                    ? "Предпросмотр перехода"
                    : "Оплата через Bybit"}
            </h2>
            <p>
              {paid
                ? "Bybit подтвердил платёж. Статус заявления обновлён."
                : !pending
                  ? "Платёж не имеет статуса успешной оплаты."
                  : "Проверьте сумму перед продолжением."}
            </p>
            {settings?.preview && (
              <div className="payment-notice">
                Это демонстрация перехода: деньги не списываются, заявление не
                оплачивается.
              </div>
            )}
            {error && <p role="alert">{error}</p>}
            {payment?.status === "pending" && (
              <p role="status">
                Платёж ожидает подтверждения. После оплаты проверьте статус.
              </p>
            )}
            {settings && pending && (!payment || payment.confirmationUrl) && (
              <button
                className="button payment-button"
                disabled={busy}
                onClick={proceed}
              >
                {busy
                  ? "Подождите…"
                  : settings.preview
                    ? params.get("stage") === "provider"
                      ? "Завершить предпросмотр"
                      : "Посмотреть переход к оплате"
                    : "Перейти в Bybit →"}
              </button>
            )}
            {payment?.status === "pending" && !settings?.preview && (
              <button
                className="button button-outline button-wide"
                disabled={busy}
                onClick={check}
              >
                Проверить оплату
              </button>
            )}
            <button
              className="button button-outline button-wide"
              disabled={busy || !settings}
              onClick={test}
            >
              Оплатить
            </button>
            <p className="test-payment-note">
              Тестовый режим: эта кнопка проверяет связь с Bybit. Деньги не
              списываются.
            </p>
            <p role="status">{connection}</p>
            <a
              className="payment-return"
              href={
                payment ? `/?payment=${encodeURIComponent(payment.id)}` : "/"
              }
            >
              Вернуться в кабинет
            </a>
          </section>
        </div>
      </main>
    </div>
  );
}
