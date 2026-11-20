import { FormEvent, useState } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import type { SupportedLocale } from "../../config/env.config";
import { appPaths, isWorkspaceHref } from "../../routing/appPaths";
import { AuthSessionService } from "../../services/AuthSessionService";
import { ApiNetworkError } from "../../services/HttpClient";
import styles from "../../RouteNotice.module.css";

const auth = new AuthSessionService();

interface Props {
  readonly locale: SupportedLocale;
  readonly onSignedIn: () => void;
}

export function LoginPage({ locale, onSignedIn }: Props) {
  const navigate = useNavigate();
  const { state } = useLocation();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [message, setMessage] = useState("");
  const [busy, setBusy] = useState(false);
  const arabic = locale === "ar";

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;
    setBusy(true);
    setMessage("");
    try {
      await auth.login(email.trim(), password);
      onSignedIn();
      const next: unknown = state?.next;
      navigate(isWorkspaceHref(next) ? next : appPaths.resources, {
        replace: true,
      });
    } catch (error) {
      const rejected =
        error instanceof ApiNetworkError && error.statusCode === 401;
      setMessage(
        rejected
          ? arabic
            ? "تحقق من البريد الإلكتروني وكلمة المرور."
            : "Check your email and password."
          : arabic
            ? "تعذر تسجيل الدخول الآن."
            : "Couldn’t sign in right now.",
      );
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className={styles.notice}>
      <h1>{arabic ? "تسجيل الدخول" : "Log in"}</h1>
      <form className={styles.form} onSubmit={submit}>
        <label>
          {arabic ? "البريد الإلكتروني" : "Email"}
          <input
            type="email"
            autoComplete="username"
            maxLength={254}
            required
            value={email}
            onChange={(event) => setEmail(event.target.value)}
          />
        </label>
        <label>
          {arabic ? "كلمة المرور" : "Password"}
          <input
            type="password"
            autoComplete="current-password"
            maxLength={128}
            required
            value={password}
            onChange={(event) => setPassword(event.target.value)}
          />
        </label>
        <button type="submit" disabled={busy}>
          {arabic ? "تسجيل الدخول" : "Log in"}
        </button>
        {message && <p role="status">{message}</p>}
      </form>
      <Link to="/">{arabic ? "العودة للرئيسية" : "Back to home"}</Link>
    </main>
  );
}
