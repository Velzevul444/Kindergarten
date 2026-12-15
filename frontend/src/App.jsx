import { useEffect, useState } from "react";
import { hasSession, request } from "./api/client";
import AuthPage from "./features/auth/AuthPage";
import Workspace from "./features/workspace/Workspace";
import Checkout from "./features/payments/Checkout";
export default function App() {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(hasSession);
  const [error, setError] = useState("");
  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    let active = true;
    const ended = () => {
      setUser(null);
      setLoading(false);
    };
    window.addEventListener("session-ended", ended);
    if (hasSession()) {
      setLoading(true);
      setError("");
      request("/auth/me")
        .then((u) => {
          if (active) setUser(u);
        })
        .catch((e) => {
          if (active) setError(e.message);
        })
        .finally(() => {
          if (active) setLoading(false);
        });
    }
    return () => {
      active = false;
      window.removeEventListener("session-ended", ended);
    };
  }, [attempt]);
  if (loading)
    return (
      <main className="loading-screen" role="status">
        Загружаем кабинет…
      </main>
    );
  if (!user)
    return (
      <>
        {error && (
          <div className="session-banner" role="alert">
            {error}{" "}
            <button onClick={() => setAttempt((a) => a + 1)}>Повторить</button>
          </div>
        )}
        <AuthPage onLogin={setUser} />
      </>
    );
  return window.location.pathname === "/checkout.html" ? (
    <Checkout />
  ) : (
    <Workspace user={user} />
  );
}
