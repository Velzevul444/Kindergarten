import { expect, it, vi } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import AuthPage from "./AuthPage";
import { request, saveSession } from "../../api/client";
vi.mock("../../api/client", () => ({ request: vi.fn(), saveSession: vi.fn() }));
it("logs in with form values and stores the issued session", async () => {
  const tokens = {
    accessToken: "x",
    refreshToken: "y",
    name: "Иван",
    email: "ivan@example.invalid",
  };
  request.mockResolvedValue(tokens);
  const onLogin = vi.fn();
  render(<AuthPage onLogin={onLogin} />);
  fireEvent.change(screen.getByLabelText("Электронная почта"), {
    target: { value: "ivan@example.invalid" },
  });
  fireEvent.change(screen.getByLabelText("Пароль"), {
    target: { value: "password" },
  });
  fireEvent.click(screen.getByRole("button", { name: "Войти в систему" }));
  await waitFor(() => expect(saveSession).toHaveBeenCalledWith(tokens));
  expect(onLogin).toHaveBeenCalled();
});
