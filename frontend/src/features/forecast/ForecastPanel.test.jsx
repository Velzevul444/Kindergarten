import { expect, it, vi } from "vitest";
import { render, screen, waitFor, fireEvent } from "@testing-library/react";
import ForecastPanel from "./ForecastPanel";
import { request } from "../../api/client";
vi.mock("../../api/client", () => ({ request: vi.fn() }));
const summary = {
  history: [
    { month: "2023-01", count: 3 },
    { month: "2023-02", count: 0 },
  ],
  currentMonth: "2026-11",
  currentCount: 11,
  total: 1500,
  activeMonths: 46,
  canTrain: true,
  state: "untrained",
  message: "Данные готовы.",
};
it("calls the training API and displays six server predictions", async () => {
  const result = {
    forecast: ["12", "01", "02", "03", "04", "05"].map((month, i) => ({
      month: `${i ? 2027 : 2026}-${month}`,
      count: 25 + i,
    })),
    validation: [],
    mae: 2.1,
    baselineMae: 3.2,
  };
  let trained = false;
  request.mockImplementation(async (path) => {
    if (path.endsWith("/train")) trained = true;
    return trained
      ? { ...summary, state: "ready", message: "Прогноз рассчитан.", result }
      : summary;
  });
  render(<ForecastPanel />);
  const button = await screen.findByRole("button", { name: "Прогнозировать" });
  await waitFor(() => expect(button).toBeEnabled());
  fireEvent.click(button);
  await screen.findByText("Прогноз рассчитан.");
  expect(request).toHaveBeenCalledWith("/workspace/analytics/train", {
    method: "POST",
  });
  expect(screen.getByText("165")).toBeInTheDocument();
  expect(
    screen.getByRole("img", {
      name: "История заявлений и прогноз на 6 месяцев",
    }),
  ).toBeInTheDocument();
});
it("explains insufficient history and disables prediction", async () => {
  request.mockResolvedValue({
    ...summary,
    canTrain: false,
    state: "insufficient",
    message: "Недостаточно истории.",
  });
  render(<ForecastPanel />);
  await screen.findByText("Недостаточно истории.");
  expect(screen.getByRole("button", { name: "Прогнозировать" })).toBeDisabled();
});
