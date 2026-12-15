import { beforeEach, expect, it, vi } from "vitest";
import { render, screen, fireEvent, waitFor } from "@testing-library/react";
import RecordDialog from "./RecordDialog";
import { request } from "../../api/client";
vi.mock("../../api/client", () => ({ request: vi.fn() }));
beforeEach(() => {
  HTMLDialogElement.prototype.showModal = function () {
    this.open = true;
  };
  HTMLDialogElement.prototype.close = function () {
    this.open = false;
  };
});
it("saves an edited application with numeric parent id and preserves its historical date", async () => {
  request.mockResolvedValue({ id: 7 });
  const onSaved = vi.fn();
  render(
    <RecordDialog
      type="enrollments"
      record={{
        id: 7,
        childName: "Иван Петров",
        parentId: 3,
        createdAt: "2023-01-03",
        status: "Review",
      }}
      parents={[{ id: 3, name: "Петров", email: "p@example.invalid" }]}
      onClose={() => {}}
      onSaved={onSaved}
    />,
  );
  fireEvent.change(screen.getByLabelText("ФИО ребёнка"), {
    target: { value: "Иван Иванов" },
  });
  fireEvent.click(screen.getByRole("button", { name: "Сохранить" }));
  await waitFor(() =>
    expect(request).toHaveBeenCalledWith("/workspace/enrollments/7", {
      method: "PUT",
      body: {
        childName: "Иван Иванов",
        parentId: 3,
        createdAt: "2023-01-03",
        status: "Review",
      },
    }),
  );
  expect(onSaved).toHaveBeenCalledWith({ id: 7 }, false);
});
it("keeps the form open and displays a server validation error", async () => {
  request.mockRejectedValue(new Error("Телефон уже занят"));
  render(
    <RecordDialog
      type="parents"
      record={{ id: 1, name: "Иван", email: "a@example.invalid", phone: "123" }}
      parents={[]}
      onClose={() => {}}
      onSaved={vi.fn()}
    />,
  );
  fireEvent.click(screen.getByRole("button", { name: "Сохранить" }));
  await screen.findByText("Телефон уже занят");
  expect(screen.getByRole("button", { name: "Сохранить" })).toBeEnabled();
});
