let refreshPromise;
let generation = 0;
export function saveSession(tokens) {
  localStorage.setItem("kindergarten.access", tokens.accessToken);
  localStorage.setItem("kindergarten.refresh", tokens.refreshToken);
}
export function clearSession() {
  generation++;
  localStorage.removeItem("kindergarten.access");
  localStorage.removeItem("kindergarten.refresh");
  window.dispatchEvent(new Event("session-ended"));
}
export function hasSession() {
  return Boolean(localStorage.getItem("kindergarten.access"));
}
async function refreshSession() {
  const token = localStorage.getItem("kindergarten.refresh");
  if (!token) return false;
  const started = generation;
  const response = await fetch("/api/auth/refresh", {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ refreshToken: token }),
  });
  if (!response.ok || started !== generation) return false;
  const tokens = await response.json();
  if (started !== generation) return false;
  saveSession(tokens);
  return true;
}
export async function request(path, options = {}, retry = true) {
  const headers = new Headers(options.headers);
  const token = localStorage.getItem("kindergarten.access");
  if (token) headers.set("Authorization", `Bearer ${token}`);
  const body =
    options.body && typeof options.body !== "string"
      ? JSON.stringify(options.body)
      : options.body;
  if (body) headers.set("Content-Type", "application/json");
  const response = await fetch(`/api${path}`, { ...options, headers, body });
  if (
    response.status === 401 &&
    ![
      "/auth/login",
      "/auth/register",
      "/auth/registration-code",
      "/auth/refresh",
    ].includes(path)
  ) {
    if (retry) {
      if (!refreshPromise)
        refreshPromise = refreshSession().finally(() => {
          refreshPromise = null;
        });
      if (await refreshPromise) return request(path, options, false);
    }
    clearSession();
    throw new Error("Сеанс завершён. Войдите снова.");
  }
  if (response.status === 204) return null;
  const json = (response.headers.get("content-type") || "").includes(
    "application/json",
  );
  const value = json ? await response.json() : await response.text();
  if (!response.ok)
    throw new Error(
      json
        ? value.message || value.error || "Ошибка запроса"
        : value || "Ошибка запроса",
    );
  return value;
}
export async function logout() {
  try {
    await request("/auth/logout", {
      method: "POST",
      body: { refreshToken: localStorage.getItem("kindergarten.refresh") },
    });
  } finally {
    clearSession();
  }
}
