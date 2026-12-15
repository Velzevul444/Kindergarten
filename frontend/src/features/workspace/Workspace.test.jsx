import { expect, it, vi } from "vitest";
import { render, screen, waitFor, fireEvent } from "@testing-library/react";
import Workspace from "./Workspace";
import { request } from "../../api/client";
vi.mock("../../api/client", () => ({ request: vi.fn(), logout: vi.fn() }));
vi.mock("../forecast/ForecastPanel", () => ({
  default: () => <section>Аналитика</section>,
}));
it("paginates applications and sends year filters to the server", async () => {
  const items = Array.from({ length: 30 }, (_, i) => ({
    id: i + 1,
    childName: `Ребёнок ${i + 1}`,
    parentId: 1,
    status: "New",
    createdAt: "2023-01-03",
  }));
  request.mockImplementation(async (path) =>
    path === "/workspace/parents"
      ? [{ id: 1, name: "Иван Петров", email: "a@example.invalid", phone: "1" }]
      : items,
  );
  render(<Workspace user={{ name: "Пользователь" }} />);
  await screen.findByText("Ребёнок 25");
  expect(screen.queryByText("Ребёнок 26")).not.toBeInTheDocument();
  fireEvent.click(screen.getByRole("button", { name: "Далее" }));
  expect(screen.getByText("Ребёнок 26")).toBeInTheDocument();
  fireEvent.change(screen.getByLabelText("Год"), { target: { value: "2023" } });
  await waitFor(() =>
    expect(request).toHaveBeenCalledWith(
      "/workspace/enrollments?dateFrom=2023-01-01&dateTo=2023-12-31",
      expect.anything(),
    ),
  );
  expect(screen.getByLabelText("С даты")).toHaveValue("2023-01-01");
});
