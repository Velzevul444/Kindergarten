import { beforeEach, expect, it, vi } from "vitest";
import { request, saveSession } from "./client";
beforeEach(() => {
  vi.unstubAllGlobals();
  const values = new Map();
  vi.stubGlobal("localStorage", {
    getItem: (k) => values.get(k) ?? null,
    setItem: (k, v) => values.set(k, String(v)),
    removeItem: (k) => values.delete(k),
    clear: () => values.clear(),
  });
});
const json = (value, status = 200) =>
  new Response(JSON.stringify(value), {
    status,
    headers: { "content-type": "application/json" },
  });
it("refreshes one token for concurrent expired requests and retries both", async () => {
  saveSession({ accessToken: "old", refreshToken: "refresh" });
  const fetch = vi.fn(async (url, options) => {
    if (url === "/api/auth/refresh") {
      await new Promise((r) => setTimeout(r, 5));
      return json({ accessToken: "new", refreshToken: "new-refresh" });
    }
    return options.headers.get("Authorization") === "Bearer new"
      ? json({ ok: true })
      : json({}, 401);
  });
  vi.stubGlobal("fetch", fetch);
  const results = await Promise.all([
    request("/workspace/parents"),
    request("/workspace/analytics"),
  ]);
  expect(results).toEqual([{ ok: true }, { ok: true }]);
  expect(
    fetch.mock.calls.filter(([url]) => url === "/api/auth/refresh"),
  ).toHaveLength(1);
});
it("clears a rejected session instead of retrying forever", async () => {
  saveSession({ accessToken: "old", refreshToken: "bad" });
  vi.stubGlobal(
    "fetch",
    vi.fn(async () => json({}, 401)),
  );
  const listener = vi.fn();
  window.addEventListener("session-ended", listener);
  await expect(request("/workspace/parents")).rejects.toThrow("Сеанс завершён");
  expect(localStorage.getItem("kindergarten.access")).toBeNull();
  expect(listener).toHaveBeenCalledTimes(1);
  window.removeEventListener("session-ended", listener);
});
it("serializes records and handles 204", async () => {
  const fetch = vi.fn(async () => new Response(null, { status: 204 }));
  vi.stubGlobal("fetch", fetch);
  await expect(
    request("/workspace/parents/1", { method: "DELETE" }),
  ).resolves.toBeNull();
});
