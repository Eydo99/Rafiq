import "@testing-library/jest-dom";
import { render, screen } from "@testing-library/react";
import { AppConfigProvider } from "../../../controllers/AppConfigContext";
import { MessageBubble } from "../components/MessageBubble.view";
import type { LocalMessage } from "../types/chat.types";

function makeMessage(overrides: Partial<LocalMessage> = {}): LocalMessage {
  return {
    id: "m-1",
    roomId: "r-1",
    senderId: "user-other",
    senderName: "Ahmed",
    kind: "TEXT",
    body: "Hello class",
    status: "VISIBLE",
    createdAt: "2026-11-20T18:31:00Z",
    ...overrides,
  };
}

function renderBubble(
  props: Partial<React.ComponentProps<typeof MessageBubble>> = {},
) {
  return render(
    <AppConfigProvider>
      <MessageBubble
        message={makeMessage()}
        isOwn={false}
        showHeader={true}
        isLatestOwn={false}
        {...props}
      />
    </AppConfigProvider>,
  );
}

describe("MessageBubble", () => {
  it("renders own vs others and escapes script tags as plain text", () => {
    renderBubble({
      message: makeMessage({ body: "<script>alert(1)</script>" }),
      isOwn: false,
    });

    const textNode = screen.getByText("<script>alert(1)</script>");
    expect(textNode).toBeInTheDocument();
    expect(textNode.tagName).toBe("P");
  });

  it("sets dir='auto' on Arabic message text", () => {
    renderBubble({
      message: makeMessage({ body: "ممكن حد يقولي ميعاد تسليم شيت 4؟" }),
    });

    const paragraph = screen.getByText("ممكن حد يقولي ميعاد تسليم شيت 4؟");
    expect(paragraph).toHaveAttribute("dir", "auto");
  });

  it("renders Sending, Sent, and Not sent labels for own messages", () => {
    const { rerender } = renderBubble({
      message: makeMessage({ localState: "sending" }),
      isOwn: true,
      isLatestOwn: true,
    });
    expect(screen.getByText("Sending")).toBeInTheDocument();

    rerender(
      <AppConfigProvider>
        <MessageBubble
          message={makeMessage({ localState: "sent" })}
          isOwn={true}
          showHeader={true}
          isLatestOwn={true}
        />
      </AppConfigProvider>,
    );
    expect(screen.getByText("Sent")).toBeInTheDocument();

    rerender(
      <AppConfigProvider>
        <MessageBubble
          message={makeMessage({
            localState: "failed",
            clientMessageId: "c-1",
          })}
          isOwn={true}
          showHeader={true}
          isLatestOwn={true}
          onRetry={jest.fn()}
        />
      </AppConfigProvider>,
    );
    expect(screen.getByText("Not sent")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "Retry" })).toBeInTheDocument();
  });

  it("renders ReplyQuote, VaultCard, and deleted placeholder from mock props", () => {
    const { rerender } = renderBubble({
      message: makeMessage({
        replyTo: {
          id: "p-1",
          authorName: "Nour",
          snippet: "Original question",
        },
        replyCount: 3,
        attachedItem: {
          id: "v-1",
          type: "SHEET",
          title: "Sheet 4: Dynamic Programming",
          subject: "CSE321",
          deadline: "Due Tue 3 Nov",
          state: "UPDATED",
        },
      }),
    });

    expect(screen.getByText("Nour")).toBeInTheDocument();
    expect(screen.getByText("Original question")).toBeInTheDocument();
    expect(
      screen.getByText("Sheet 4: Dynamic Programming"),
    ).toBeInTheDocument();
    expect(screen.getByText("Updated")).toBeInTheDocument();
    expect(screen.getByText("3 replies")).toBeInTheDocument();

    rerender(
      <AppConfigProvider>
        <MessageBubble
          message={makeMessage({ status: "REMOVED_BY_MODERATOR" })}
          isOwn={false}
          showHeader={true}
          isLatestOwn={false}
        />
      </AppConfigProvider>,
    );
    expect(screen.getByText("This message was deleted")).toBeInTheDocument();
  });
});
