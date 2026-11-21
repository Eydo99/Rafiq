import "@testing-library/jest-dom";
import { fireEvent, render, screen } from "@testing-library/react";
import { AppConfigProvider } from "../../../controllers/AppConfigContext";
import {
  MAX_MESSAGE_LENGTH,
  MessageComposer,
} from "../components/MessageComposer.view";

function renderComposer(
  props: Partial<React.ComponentProps<typeof MessageComposer>> = {},
) {
  const onSend = props.onSend ?? jest.fn();
  render(
    <AppConfigProvider>
      <MessageComposer onSend={onSend} {...props} />
    </AppConfigProvider>,
  );
  return { onSend };
}

describe("MessageComposer", () => {
  it("disables Send when empty or whitespace-only", () => {
    renderComposer();
    const input = screen.getByRole("textbox", { name: "Message" });
    const sendBtn = screen.getByRole("button", { name: "Send" });

    expect(sendBtn).toBeDisabled();

    fireEvent.change(input, { target: { value: "   \n\t  " } });
    expect(sendBtn).toBeDisabled();

    fireEvent.change(input, { target: { value: "Hello" } });
    expect(sendBtn).not.toBeDisabled();
  });

  it("allows 2000 characters and blocks 2001 characters", () => {
    renderComposer();
    const input = screen.getByRole("textbox", { name: "Message" });
    const sendBtn = screen.getByRole("button", { name: "Send" });

    fireEvent.change(input, {
      target: { value: "a".repeat(MAX_MESSAGE_LENGTH) },
    });
    expect(sendBtn).not.toBeDisabled();

    fireEvent.change(input, {
      target: { value: "a".repeat(MAX_MESSAGE_LENGTH + 1) },
    });
    expect(sendBtn).toBeDisabled();
  });

  it("sends on Enter and adds a newline on Shift+Enter", () => {
    const { onSend } = renderComposer();
    const input = screen.getByRole("textbox", { name: "Message" });

    fireEvent.change(input, { target: { value: "Line 1" } });
    fireEvent.keyDown(input, { key: "Enter", shiftKey: true });
    expect(onSend).not.toHaveBeenCalled();

    fireEvent.keyDown(input, { key: "Enter", shiftKey: false });
    expect(onSend).toHaveBeenCalledWith("Line 1");
  });

  it("disables input and send button when offline", () => {
    renderComposer({ disabled: true });
    expect(screen.getByRole("textbox", { name: "Message" })).toBeDisabled();
    expect(screen.getByRole("button", { name: "Send" })).toBeDisabled();
  });
});
