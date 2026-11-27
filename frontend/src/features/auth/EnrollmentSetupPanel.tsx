import { useEffect, useMemo, useState } from "react";
import { QRCodeSVG } from "qrcode.react";
import { EnrollmentSetup } from "../../services/AuthSessionService";

interface Props {
  readonly setup: EnrollmentSetup;
  readonly onRestart: () => void;
}

function readSetupKey(provisioningUri: string): string {
  try {
    const uri = new URL(provisioningUri);
    if (
      uri.protocol !== "otpauth:" ||
      uri.hostname !== "totp" ||
      !uri.searchParams.get("secret")
    ) {
      return "";
    }
    return uri.searchParams.get("secret") || "";
  } catch {
    return "";
  }
}

function isExpired(expirationTime: string): boolean {
  const expiration = Date.parse(expirationTime);
  return !Number.isFinite(expiration) || expiration <= Date.now();
}

export function EnrollmentSetupPanel({ setup, onRestart }: Props) {
  const [expired, setExpired] = useState(() => isExpired(setup.expirationTime));
  const setupKey = useMemo(
    () => readSetupKey(setup.provisioningUri),
    [setup.provisioningUri],
  );
  const expirationTimestamp = Date.parse(setup.expirationTime);
  const hasValidProvisioningUri = Boolean(setupKey);

  useEffect(() => {
    const remaining = expirationTimestamp - Date.now();
    if (!Number.isFinite(expirationTimestamp) || remaining <= 0) {
      setExpired(true);
      return;
    }

    setExpired(false);
    const timeout = window.setTimeout(() => setExpired(true), remaining);
    return () => window.clearTimeout(timeout);
  }, [expirationTimestamp]);

  if (expired) {
    return (
      <div className="rx-setup-expired" role="alert">
        <p>
          This authenticator setup expired. Start again to get a new QR code.
        </p>
        <button className="rx-button secondary" onClick={onRestart}>
          Restart setup
        </button>
      </div>
    );
  }

  if (!hasValidProvisioningUri) {
    return (
      <div className="rx-setup-expired" role="alert">
        <p>Setup details are unavailable. Restart enrollment to try again.</p>
        <button className="rx-button secondary" onClick={onRestart}>
          Restart setup
        </button>
      </div>
    );
  }

  return (
    <div
      className="rx-setup-grid"
      role="group"
      aria-label="Authenticator setup"
    >
      <div className="rx-qr">
        <QRCodeSVG
          value={setup.provisioningUri}
          size={180}
          level="M"
          marginSize={4}
          role="img"
          aria-label="Authenticator setup QR code"
        />
        <small>Scan with your authenticator app</small>
      </div>
      <div className="rx-manual">
        <span>MANUAL SETUP KEY</span>
        <p>
          If you cannot scan the QR code, choose “enter setup key” in your
          authenticator app and enter this private key:
        </p>
        <code className="rx-provisioning-uri">{setupKey}</code>
        <small>
          Expires {new Date(setup.expirationTime).toLocaleString()}.
        </small>
      </div>
    </div>
  );
}
