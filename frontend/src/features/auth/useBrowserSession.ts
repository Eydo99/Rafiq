import { useEffect, useState } from "react";
import {
  AuthSession,
  AuthSessionService,
} from "../../services/AuthSessionService";
import { ApiNetworkError } from "../../services/HttpClient";

export type BrowserSessionStatus =
  "loading" | "signed-in" | "signed-out" | "error";

const auth = new AuthSessionService();

export function useBrowserSession() {
  const [status, setStatus] = useState<BrowserSessionStatus>("loading");
  const [account, setAccount] = useState<AuthSession | null>(null);
  const [revision, setRevision] = useState(0);

  useEffect(() => {
    let active = true;
    void auth.getSession().then(
      (session) => {
        if (active) {
          setAccount(session);
          setStatus("signed-in");
        }
      },
      (error: unknown) => {
        if (!active) return;
        const signedOut =
          error instanceof ApiNetworkError &&
          [401, 403].includes(error.statusCode);
        if (signedOut) setAccount(null);
        setStatus(signedOut ? "signed-out" : "error");
      },
    );
    return () => {
      active = false;
    };
  }, [revision]);

  function refreshSession() {
    setStatus("loading");
    setRevision((previous) => previous + 1);
  }

  return { status, account, refreshSession };
}
