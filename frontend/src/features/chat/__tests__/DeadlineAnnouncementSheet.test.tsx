import "@testing-library/jest-dom";
import { fireEvent, render, screen, waitFor } from "@testing-library/react";
import { AppConfigProvider } from "../../../controllers/AppConfigContext";
import { DeadlineAnnouncementSheet } from "../components/DeadlineAnnouncementSheet.view";

beforeAll(() => {
  // JSDOM does not implement the native dialog methods.
  Object.defineProperties(HTMLDialogElement.prototype, {
    showModal: {
      configurable: true,
      value(this: HTMLDialogElement) {
        this.open = true;
      },
    },
    close: {
      configurable: true,
      value(this: HTMLDialogElement) {
        this.open = false;
      },
    },
  });
});

it("keeps the announcement local until the reviewed draft is confirmed", async () => {
  const onSend = jest.fn().mockResolvedValue(undefined);
  const onClose = jest.fn();
  const deadline = "2099-01-20T12:00";

  render(
    <AppConfigProvider>
      <DeadlineAnnouncementSheet
        memberCount={4}
        subjects={[{ id: "algorithms", name: "Algorithms" }]}
        onSend={onSend}
        onClose={onClose}
      />
    </AppConfigProvider>,
  );

  fireEvent.change(screen.getByLabelText("Title"), {
    target: { value: "Exam registration" },
  });
  fireEvent.change(screen.getByLabelText("Subject"), {
    target: { value: "algorithms" },
  });
  fireEvent.change(screen.getByLabelText("Deadline"), {
    target: { value: "2000-01-01T12:00" },
  });
  fireEvent.change(screen.getByLabelText("Message"), {
    target: { value: "Register by noon." },
  });
  fireEvent.click(screen.getByRole("button", { name: "Review announcement" }));
  expect(screen.getByRole("alert")).toHaveTextContent(
    "Choose a deadline in the future.",
  );
  expect(onSend).not.toHaveBeenCalled();

  fireEvent.change(screen.getByLabelText("Deadline"), {
    target: { value: deadline },
  });
  fireEvent.click(screen.getByRole("button", { name: "Review announcement" }));

  expect(
    screen.getByRole("heading", { name: "Review before it reaches 4 members" }),
  ).toBeVisible();
  expect(screen.getByText("Exam registration")).toBeVisible();
  expect(screen.getByText("Algorithms")).toBeVisible();
  expect(onSend).not.toHaveBeenCalled();

  fireEvent.click(screen.getByRole("button", { name: "Send to class" }));

  await waitFor(() => expect(onClose).toHaveBeenCalledTimes(1));
  expect(onSend).toHaveBeenCalledTimes(1);
  expect(onSend).toHaveBeenCalledWith({
    announcementTitle: "Exam registration",
    subjectId: "algorithms",
    deadline: new Date(deadline).toISOString(),
    body: "Register by noon.",
  });
});
