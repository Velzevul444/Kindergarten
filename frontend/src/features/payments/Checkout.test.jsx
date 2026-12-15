import { expect, it, vi } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import Checkout from "./Checkout";
import { request } from "../../api/client";
vi.mock("../../api/client", () => ({ request: vi.fn() }));
it("labels a successful connection check as a test without creating a payment", async () => {
  window.history.replaceState(null, "", "/checkout.html?enrollment=1");
  vi.stubGlobal("sessionStorage", { getItem: () => null });
  request.mockImplementation(async (path) => {
    if (path === "/workspace/payment-settings")
      return { preview: true, amount: 200, currency: "USDT" };
    if (path === "/workspace/enrollments") return [{ id: 1 }];
    if (path === "/workspace/bybit/connection-check")
      return { connected: true, retCode: 0 };
    throw Error("Unexpected endpoint: " + path);
  });
  render(<Checkout />);
  const button = screen.getByRole("button", { name: "Оплатить" });
  await waitFor(() => expect(button).toBeEnabled());
  fireEvent.click(button);
  await screen.findByText(/✓ Оплачено — тестовый режим/);
  expect(request.mock.calls.every(([path]) => !path.endsWith("/payment"))).toBe(
    true,
  );
  window.history.replaceState(null, "", "/");
  vi.unstubAllGlobals();
});
