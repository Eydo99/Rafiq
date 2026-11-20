import "@testing-library/jest-dom";
import { useEffect } from "react";
import { render, screen, waitFor } from "@testing-library/react";
import {
  AppConfigProvider,
  useAppConfig,
} from "../../../controllers/AppConfigContext";
import { ChatRow } from "../components/ChatRow.view";
import { MessageComposer } from "../components/MessageComposer.view";
import { CHAT_STRINGS } from "../i18n/chat.strings";

function ArabicHarness() {
  const { setLocale } = useAppConfig();
  useEffect(() => {
    setLocale("ar");
  }, [setLocale]);

  return (
    <>
      <ChatRow
        roomTitle={CHAT_STRINGS.ar.general}
        memberCount={142}
        isMuted={false}
        onToggleMute={jest.fn()}
        focusMode={false}
        onToggleFocus={jest.fn()}
      />
      <MessageComposer onSend={jest.fn()} />
    </>
  );
}

describe("chatI18n", () => {
  it("has no missing translation keys in either English or Arabic", () => {
    const enKeys = Object.keys(CHAT_STRINGS.en).sort();
    const arKeys = Object.keys(CHAT_STRINGS.ar).sort();
    expect(arKeys).toEqual(enKeys);

    for (const key of enKeys) {
      expect(
        CHAT_STRINGS.en[key as keyof typeof CHAT_STRINGS.en].trim().length,
      ).toBeGreaterThan(0);
      expect(
        CHAT_STRINGS.ar[key as keyof typeof CHAT_STRINGS.ar].trim().length,
      ).toBeGreaterThan(0);
    }
  });

  it("renders Arabic labels and sets RTL direction on the document", async () => {
    render(
      <AppConfigProvider>
        <ArabicHarness />
      </AppConfigProvider>,
    );

    await waitFor(() => {
      expect(document.documentElement.dir).toBe("rtl");
      expect(document.documentElement.lang).toBe("ar");
    });

    expect(screen.getByText("عام")).toBeInTheDocument();
    expect(screen.getByText("تركيز")).toBeInTheDocument();
    expect(screen.getByPlaceholderText("اكتب للدفعة...")).toBeInTheDocument();
    expect(screen.getByRole("button", { name: "إرسال" })).toBeInTheDocument();
  });
});
