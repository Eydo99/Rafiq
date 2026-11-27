/// <reference types="jest" />
import "@testing-library/jest-dom";
import { act, fireEvent, render, screen } from "@testing-library/react";
import { EnrollmentSetup } from "../../services/AuthSessionService";
import { EnrollmentSetupPanel } from "./EnrollmentSetupPanel";

const provisioningUri =
  "otpauth://totp/Rafiq:student%40example.test?secret=PRIVATE_SETUP_SECRET&issuer=Rafiq&algorithm=SHA1&digits=6&period=30";

function createSetup(expirationTime: string): EnrollmentSetup {
  return { provisioningUri, expirationTime };
}

it("renders the server provisioning URI as a local QR with a manual-key fallback", () => {
  render(
    <EnrollmentSetupPanel
      setup={createSetup("2099-01-01T00:00:00Z")}
      onRestart={jest.fn()}
    />,
  );

  expect(
    screen.getByRole("img", { name: "Authenticator setup QR code" }),
  ).toBeVisible();
  expect(
    screen.getByRole("img", { name: "Authenticator setup QR code" }),
  ).toHaveAttribute("viewBox");
  expect(screen.getByText("PRIVATE_SETUP_SECRET")).toBeVisible();
  expect(screen.queryByText(provisioningUri)).toBeNull();
  expect(
    screen.getByRole("group", { name: "Authenticator setup" }),
  ).toBeVisible();
});

it("hides the QR and setup key after expiry and allows restarting setup", () => {
  jest.useFakeTimers();
  jest.setSystemTime(new Date("2026-11-27T12:00:00Z"));
  const onRestart = jest.fn();
  const { unmount } = render(
    <EnrollmentSetupPanel
      setup={createSetup("2026-11-27T12:00:01Z")}
      onRestart={onRestart}
    />,
  );

  expect(
    screen.getByRole("img", { name: "Authenticator setup QR code" }),
  ).toBeVisible();
  act(() => {
    jest.advanceTimersByTime(1001);
  });

  expect(screen.getByRole("alert")).toHaveTextContent(
    "This authenticator setup expired.",
  );
  expect(
    screen.queryByRole("img", { name: "Authenticator setup QR code" }),
  ).toBeNull();
  expect(screen.queryByText("PRIVATE_SETUP_SECRET")).toBeNull();
  fireEvent.click(screen.getByRole("button", { name: "Restart setup" }));
  expect(onRestart).toHaveBeenCalledTimes(1);

  unmount();
  jest.useRealTimers();
});

it("does not render malformed or non-TOTP provisioning data", () => {
  render(
    <EnrollmentSetupPanel
      setup={{
        provisioningUri: "https://example.test/?secret=PRIVATE_SETUP_SECRET",
        expirationTime: "2099-01-01T00:00:00Z",
      }}
      onRestart={jest.fn()}
    />,
  );

  expect(screen.getByRole("alert")).toHaveTextContent(
    "Setup details are unavailable.",
  );
  expect(
    screen.queryByRole("img", { name: "Authenticator setup QR code" }),
  ).toBeNull();
  expect(screen.queryByText("PRIVATE_SETUP_SECRET")).toBeNull();
});
