import { useState } from "react";
import { request, saveSession } from "../../api/client";
import Brand from "../../components/Brand";
export default function AuthPage({ onLogin }) {
  const [register, setRegister] = useState(false);
  const [busy, setBusy] = useState(false);
  const [message, setMessage] = useState("");
  async function submit(event) {
    event.preventDefault();
    setBusy(true);
    setMessage("");
    const values = Object.fromEntries(new FormData(event.currentTarget));
    try {
      const tokens = await request(
        register ? "/auth/register" : "/auth/login",
        { method: "POST", body: values },
      );
      saveSession(tokens);
      onLogin({ name: tokens.name, email: tokens.email });
    } catch (e) {
      setMessage(e.message);
    } finally {
      setBusy(false);
    }
  }
  async function sendCode(event) {
    const email = event.currentTarget.form.elements.email;
    if (!email.reportValidity()) return;
    setBusy(true);
    try {
      await request("/auth/registration-code", {
        method: "POST",
        body: { email: email.value.trim() },
      });
      setMessage("Код отправлен на почту.");
    } catch (e) {
      setMessage(e.message);
    } finally {
      setBusy(false);
    }
  }
  return (
    <main className="login-layout">
      <div className="login-card">
        <section className="login-main">
          <Brand />
          <p className="eyebrow">РАБОЧЕЕ ПРОСТРАНСТВО</p>
          <h1>{register ? "Давайте знакомиться" : "Рады вас видеть"}</h1>
          <p className="page-description">
            Заявления, родители и аналитика детского сада.
          </p>
          <form className="form-stack" onSubmit={submit} key={String(register)}>
            {register && (
              <label>
                Имя
                <input name="name" required maxLength={100} />
              </label>
            )}
            <label>
              Электронная почта
              <input name="email" type="email" autoComplete="email" required />
            </label>
            {register && (
              <>
                <button
                  type="button"
                  className="button button-outline"
                  disabled={busy}
                  onClick={sendCode}
                >
                  Отправить код на почту
                </button>
                <label>
                  Код из письма
                  <input
                    name="code"
                    inputMode="numeric"
                    pattern="[0-9]{6}"
                    maxLength={6}
                    autoComplete="one-time-code"
                    required
                  />
                </label>
              </>
            )}
            <label>
              Пароль
              <input
                name="password"
                type="password"
                minLength={register ? 10 : undefined}
                maxLength={72}
                autoComplete={register ? "new-password" : "current-password"}
                required
              />
            </label>
            <p role="status" className="form-message">
              {message}
            </p>
            <button
              className="button button-primary button-wide"
              disabled={busy}
            >
              {busy
                ? "Подождите…"
                : register
                  ? "Создать аккаунт"
                  : "Войти в систему"}
            </button>
          </form>
          <button
            className="button button-quiet auth-switch"
            onClick={() => {
              setRegister(!register);
              setMessage("");
            }}
            disabled={busy}
          >
            {register ? "Уже есть аккаунт? Войти" : "Создать аккаунт"}
          </button>
        </section>
        <aside className="login-aside">
          <p className="eyebrow">ЗАБОТА НАЧИНАЕТСЯ ЗДЕСЬ</p>
          <div className="welcome-art" aria-hidden="true">
            ✳
          </div>
          <h2>
            Большая забота.
            <br />
            Маленькие шаги.
          </h2>
          <p>
            Меньше времени на документы.
            <br />
            Больше внимания тем, кто растёт рядом.
          </p>
        </aside>
      </div>
    </main>
  );
}
