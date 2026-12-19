import { FormEvent, useEffect, useId, useMemo, useState } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import { CharacterStage } from "../../components/characters/CharacterStage";
import type { SupportedLocale } from "../../config/env.config";
import { useAppConfig } from "../../controllers/AppConfigContext";
import { isWorkspaceHref } from "../../routing/appPaths";
import {
  AuthSession,
  AuthSessionService,
  EnrollmentSetup,
  GoogleSignupDetails,
  RecoveryCodesResponse,
} from "../../services/AuthSessionService";
import { ApiNetworkError } from "../../services/HttpClient";
import { BrowserSessionStatus } from "./useBrowserSession";
import { EnrollmentSetupPanel } from "./EnrollmentSetupPanel";

const auth = new AuthSessionService();

interface Props {
  readonly locale: SupportedLocale;
  readonly account: AuthSession | null;
  readonly sessionStatus: BrowserSessionStatus;
  readonly onSessionChange: () => void;
}

type View = "signin" | "signup" | "mfa" | "admin-enrollment" | "security";
type SecurityStep =
  | "overview"
  | "enable"
  | "setup"
  | "codes"
  | "regenerate"
  | "replace"
  | "replace-setup"
  | "disable";

const SUPPORTED_SIGNUP_EMAIL =
  /^[A-Z0-9.!#$%&'*+/?^_`{|}~-]+@(?:gmail\.com|googlemail\.com|outlook\.com|hotmail\.com|live\.com|msn\.com|yahoo\.com|icloud\.com|me\.com|protonmail\.com|(?:[A-Z0-9-]+\.)+edu\.eg)$/i;
const SIGNUP_PASSWORD_RULES = [
  { label: "8–128 characters", pattern: /^.{8,128}$/ },
  { label: "Lowercase letter", pattern: /[a-z]/ },
  { label: "Uppercase letter", pattern: /[A-Z]/ },
  { label: "Number", pattern: /[0-9]/ },
  { label: "Special character", pattern: /[^A-Za-z0-9\s]/ },
];

const SIGNUP_CODE = /^[0-9]{6}$/;
const SIGNUP_RESEND_DELAY_MS = 60_000;
const SIGNUP_CODE_NOTICE =
  "If this address can be registered, check your inbox for a verification code.";

function isSupportedSignupEmail(email: string): boolean {
  return SUPPORTED_SIGNUP_EMAIL.test(email.trim());
}

function meetsSignupPasswordRequirements(password: string): boolean {
  return SIGNUP_PASSWORD_RULES.every(({ pattern }) => pattern.test(password));
}

function viewForPath(pathname: string): View {
  if (pathname === "/signup") return "signup";
  if (pathname === "/login/mfa/enrollment") return "admin-enrollment";
  if (pathname === "/login/mfa") return "mfa";
  if (pathname.startsWith("/account/security")) return "security";
  return "signin";
}

function getApiMessage(error: unknown, fallback: string): string {
  if (!(error instanceof ApiNetworkError)) return fallback;
  if (error.statusCode === 401)
    return "Those details could not be verified. Check them and try again.";
  if (error.statusCode === 403)
    return "This action is not available for your account.";
  if (error.statusCode === 409)
    return "A security change is already pending or has already been completed.";
  if (error.statusCode === 400)
    return "Some of the information needs correction. Review the fields and try again.";
  return fallback;
}

function PublicShell({
  active,
  children,
  locale,
}: {
  active: "signin" | "signup";
  children: React.ReactNode;
  locale: SupportedLocale;
}) {
  const { isDark, toggleTheme } = useAppConfig();
  const navigate = useNavigate();
  const arabic = locale === "ar";
  const [passwordFocused, setPasswordFocused] = useState(false);

  return (
    <main className={`rx-public ${isDark ? "night" : ""}`}>
      <div className="rx-public-canvas">
        <header className="rx-public-header">
          <Link className="rx-brand" to="/" aria-label="Rafiq home">
            <img
              src={`/brand/rafiq-nav-${isDark ? "dark" : "light"}-ltr.svg`}
              alt="Rafiq"
            />
          </Link>
          <div>
            <button
              className={active === "signin" ? "active" : ""}
              onClick={() => navigate("/login")}
            >
              {arabic ? "دخول" : "Sign in"}
            </button>
            <button
              className={active === "signup" ? "active" : ""}
              onClick={() => navigate("/signup")}
            >
              {arabic ? "حساب جديد" : "Create account"}
            </button>
            <button
              className="rx-theme"
              onClick={toggleTheme}
              aria-label="Switch color theme"
            >
              <span aria-hidden="true">{isDark ? "☼" : "◐"}</span>
            </button>
          </div>
        </header>
        <div
          className="rx-public-grid"
          onFocusCapture={(ev) => {
            const el = ev.target as HTMLElement | null;
            if (el?.closest(".rx-input-password")) {
              setPasswordFocused(true);
            }
          }}
          onBlurCapture={(ev) => {
            const next = ev.relatedTarget as HTMLElement | null;
            if (!next?.closest?.(".rx-input-password")) {
              setPasswordFocused(false);
            }
          }}
        >
          <CampusArtwork
            passwordFocused={passwordFocused}
            arabic={arabic}
            active={active}
          />
          <section className="rx-form-stage">{children}</section>
        </div>
        <footer className="rx-public-footer">
          <span>رفيق · Made for Egyptian university life</span>
          <span>Secure sign-in · Private by design</span>
        </footer>
      </div>
    </main>
  );
}

function CampusArtwork({
  passwordFocused,
  arabic,
  active,
}: {
  readonly passwordFocused: boolean;
  readonly arabic: boolean;
  readonly active: "signin" | "signup";
}) {
  const speechLine = passwordFocused
    ? arabic
      ? "مغمض عيني أهو.. اكتب الباسورد براحتك في أمان! 🙈"
      : "Eyes closed! Type your password safely — I'm not peeking."
    : active === "signup"
      ? arabic
        ? "أهلاً بيك في عيلة رفيق! خطوة واحدة وتبقى دفعتك كلها في مكان واحد."
        : "Welcome to Rafiq! Let's get your academic space ready together."
      : arabic
        ? "وحشتنا! ادخل ويلا نكمل يومنا خطوة بخطوة بهدوء."
        : "Welcome back! Sign in and let's tackle today one calm step at a time.";

  return (
    <aside className="rx-campus" aria-label="Rafiq college companion">
      <div className="rx-sun">
        <i />
        <i />
        <i />
        <i />
      </div>
      <div className="rx-campus-copy">
        <span>YOUR COLLEGE COMPANION</span>
        <strong>Every study day feels lighter with a Rafiq.</strong>
        <small>كل حكاية جامعية محتاجة رفيق</small>
      </div>
      <div className="rx-campus-scene">
        <div className="rx-rafiq-arch">
          <div
            className="rx-rafiq-bubble"
            data-peeking={!passwordFocused}
            dir={arabic ? "rtl" : "ltr"}
          >
            {speechLine}
          </div>
          <div className="rx-rafiq-stage">
            <CharacterStage
              introSrc="/characters/rafiq-intro.webm"
              loopSrc="/characters/rafiq-loop.webm"
              overrideLoopSrc="/characters/rafiq-password.webm"
              overrideActive={passwordFocused}
              posterSrc="/characters/rafiq-loop.webp"
              overridePosterSrc="/characters/rafiq-password.webp"
              alt={
                passwordFocused
                  ? "Rafiq covering his eyes while you type your password"
                  : "Rafiq waving and smiling"
              }
            />
          </div>
          <div className="rx-rafiq-ground" aria-hidden="true" />
        </div>
      </div>
      <div className="rx-spark one">✦</div>
      <div className="rx-spark two">✦</div>
    </aside>
  );
}

function Heading({
  eyebrow,
  title,
  text,
}: {
  eyebrow: string;
  title: string;
  text: string;
}) {
  return (
    <div className="rx-heading">
      <span>{eyebrow}</span>
      <h1>{title}</h1>
      <p>{text}</p>
    </div>
  );
}

function Password({
  label = "Password",
  value,
  onChange,
  autoComplete = "current-password",
  showRequirements = false,
}: {
  label?: string;
  value: string;
  onChange: (value: string) => void;
  autoComplete?: string;
  showRequirements?: boolean;
}) {
  const inputId = useId();
  const requirementsId = `${inputId}-requirements`;
  const [visible, setVisible] = useState(false);
  return (
    <div className="rx-field">
      <label htmlFor={inputId}>{label}</label>
      <span className="rx-input rx-input-password">
        <input
          id={inputId}
          type={visible ? "text" : "password"}
          value={value}
          onChange={(event) => onChange(event.target.value)}
          autoComplete={autoComplete}
          aria-describedby={showRequirements ? requirementsId : undefined}
          required
          maxLength={128}
        />
        <button
          className="rx-field-action"
          type="button"
          onClick={() => setVisible((shown) => !shown)}
          aria-label={visible ? "Hide password" : "Show password"}
          aria-pressed={visible}
        >
          {visible ? "Hide" : "Show"}
        </button>
      </span>
      {showRequirements && (
        <PasswordRequirements id={requirementsId} password={value} />
      )}
    </div>
  );
}

function PasswordRequirements({
  id,
  password,
}: {
  id: string;
  password: string;
}) {
  const meetsRequirements = meetsSignupPasswordRequirements(password);
  const strength = !password
    ? 0
    : !meetsRequirements
      ? 1
      : password.length >= 14 && new Set(password).size >= 8
        ? 3
        : 2;
  const rating = ["Waiting for password", "Weak", "Moderate", "Strong"][
    strength
  ];

  return (
    <div className="rx-password-guide" id={id} data-strength={strength}>
      <div className="rx-password-guide-heading">
        <span>Password strength</span>
        <strong aria-live="polite">{rating}</strong>
      </div>
      <div className="rx-password-meter" aria-hidden="true">
        {[1, 2, 3].map((level) => (
          <span key={level} data-filled={level <= strength} />
        ))}
      </div>
      <ul className="rx-password-rules" aria-label="Password requirements">
        {SIGNUP_PASSWORD_RULES.map(({ label, pattern }) => {
          const met = pattern.test(password);
          return (
            <li key={label} data-met={met}>
              <span className="rx-password-rule-icon" aria-hidden="true">
                {met ? "✓" : "○"}
              </span>
              <span>{label}</span>
              <span className="rx-visually-hidden">
                {met ? " met" : " required"}
              </span>
            </li>
          );
        })}
      </ul>
    </div>
  );
}

function SignupCodeField({
  value,
  onChange,
}: {
  value: string;
  onChange: (value: string) => void;
}) {
  const inputId = useId();
  const [selection, setSelection] = useState({ start: 0, end: 0 });

  return (
    <div className="rx-field">
      <label htmlFor={inputId}>Six-digit verification code</label>
      <span className="rx-otp" dir="ltr">
        <input
          id={inputId}
          type="text"
          inputMode="numeric"
          autoComplete="one-time-code"
          pattern="[0-9]{6}"
          required
          value={value}
          onChange={(event) => {
            const digits = event.currentTarget.value
              .replace(/[^0-9]/g, "")
              .slice(0, 6);
            const cursor = Math.min(
              event.currentTarget.selectionStart ?? digits.length,
              digits.length,
            );
            setSelection({ start: cursor, end: cursor });
            onChange(digits);
          }}
          onSelect={(event) => {
            const { selectionStart, selectionEnd } = event.currentTarget;
            setSelection({
              start: selectionStart ?? 0,
              end: selectionEnd ?? 0,
            });
          }}
          onPaste={(event) => {
            const digits = event.clipboardData
              .getData("text")
              .replace(/[^0-9]/g, "");
            if (digits.length !== 6) return;
            event.preventDefault();
            onChange(digits);
            setSelection({ start: 6, end: 6 });
          }}
        />
        <span className="rx-otp-boxes" aria-hidden="true">
          {Array.from({ length: 6 }, (_, index) => (
            <span
              key={index}
              data-filled={Boolean(value[index])}
              data-current={
                index === Math.min(selection.start, value.length, 5)
              }
              data-selected={index >= selection.start && index < selection.end}
            >
              {value[index] || "·"}
            </span>
          ))}
        </span>
      </span>
    </div>
  );
}

function Notice({
  children,
  error = false,
}: {
  children: React.ReactNode;
  error?: boolean;
}) {
  return (
    <p
      className={`rx-notice ${error ? "error" : "success"}`}
      role={error ? "alert" : "status"}
    >
      {children}
    </p>
  );
}

function ActionButton({
  children,
  disabled,
  loading = false,
  kind = "primary",
}: {
  children: React.ReactNode;
  disabled?: boolean;
  loading?: boolean;
  kind?: "primary" | "secondary" | "danger";
}) {
  return (
    <button
      className={`rx-button ${kind} wide`}
      disabled={disabled || loading}
      type="submit"
    >
      {loading ? "One moment…" : children}
    </button>
  );
}

export function AuthExperience({
  locale,
  account,
  sessionStatus,
  onSessionChange,
}: Props) {
  const location = useLocation();
  const navigate = useNavigate();
  const [view, setView] = useState<View>(() => viewForPath(location.pathname));
  const [email, setEmail] = useState("");
  const [username, setUsername] = useState("");
  const [password, setPassword] = useState("");
  const [confirmation, setConfirmation] = useState("");
  const [pendingSignupEmail, setPendingSignupEmail] = useState("");
  const [googleSignup, setGoogleSignup] = useState<GoogleSignupDetails | null>(
    null,
  );
  const [signupCode, setSignupCode] = useState("");
  const [resendDeadline, setResendDeadline] = useState(0);
  const [resendSeconds, setResendSeconds] = useState(0);
  const [code, setCode] = useState("");
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");
  const [busy, setBusy] = useState(false);
  const [securityStep, setSecurityStep] = useState<SecurityStep>("overview");
  const [mfaEnabled, setMfaEnabled] = useState(false);
  const [setup, setSetup] = useState<EnrollmentSetup | null>(null);
  const [recoveryCodes, setRecoveryCodes] = useState<readonly string[]>([]);
  const [savedCodes, setSavedCodes] = useState(false);
  const isAdmin = Boolean(account?.roleCodes.includes("ADMIN"));
  const signedIn = account !== null;
  const googleResult = new URLSearchParams(location.search).get("google");
  const googleContinuation = view === "signup" && googleResult === "continue";
  const googleLinkSignIn =
    googleResult === "existing" || googleResult === "link-proof";
  const confirmGoogleLink =
    view === "signin" && googleResult === "confirm-link";
  const requestedNext = useMemo(() => {
    const state = location.state as { next?: unknown } | null;
    return isWorkspaceHref(state?.next) ? state.next : "/resources";
  }, [location.state]);
  const afterSignIn = googleLinkSignIn
    ? "/login?google=confirm-link"
    : requestedNext;

  useEffect(() => {
    setView(viewForPath(location.pathname));
  }, [location.pathname]);

  useEffect(() => {
    if ((view !== "signin" || confirmGoogleLink) && !googleContinuation) return;
    let active = true;
    void auth.getGoogleSignup().then(
      (details) => {
        if (!active) return;
        setGoogleSignup(details);
        if (
          (googleContinuation || googleResult === "existing") &&
          details.email
        ) {
          setEmail(details.email);
        }
      },
      () => {
        if (active) setGoogleSignup({ authorizationUrl: null, email: null });
      },
    );
    return () => {
      active = false;
    };
  }, [view, googleContinuation, googleResult, confirmGoogleLink]);

  useEffect(() => {
    if (view !== "signup" || !pendingSignupEmail || !resendDeadline) return;

    function updateCountdown() {
      const seconds = Math.max(
        0,
        Math.ceil((resendDeadline - Date.now()) / 1000),
      );
      setResendSeconds(seconds);
      if (seconds === 0) window.clearInterval(timer);
    }

    const timer = window.setInterval(updateCountdown, 1000);
    updateCountdown();
    return () => window.clearInterval(timer);
  }, [view, pendingSignupEmail, resendDeadline]);

  useEffect(() => {
    if (!signedIn || view !== "security") return;
    let active = true;
    void auth.getTotpStatus().then(
      (status) => {
        if (active) setMfaEnabled(status.enabled);
      },
      (cause: unknown) => {
        if (active)
          setError(getApiMessage(cause, "Could not load account security."));
      },
    );
    return () => {
      active = false;
    };
  }, [signedIn, view]);

  function clearFeedback() {
    setError("");
    setMessage("");
  }

  async function submitLogin(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;
    clearFeedback();
    setBusy(true);
    try {
      const result = await auth.login(email.trim(), password);
      const challengeQuery = googleLinkSignIn ? "?google=link-proof" : "";
      if (result === "mfa-required") {
        setCode("");
        navigate(`/login/mfa${challengeQuery}`, {
          replace: true,
          state: { next: requestedNext },
        });
      } else if (result === "mfa-enrollment-required") {
        navigate(`/login/mfa/enrollment${challengeQuery}`, {
          replace: true,
          state: { next: requestedNext },
        });
      } else {
        onSessionChange();
        navigate(afterSignIn, { replace: true });
      }
    } catch (cause) {
      setError(getApiMessage(cause, "Could not sign in right now."));
    } finally {
      setBusy(false);
    }
  }

  async function submitSignup(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;
    if (!isSupportedSignupEmail(email)) {
      setError(
        "Use Gmail, Outlook, Hotmail, Live, MSN, Yahoo, iCloud, Proton, or a university .edu.eg address.",
      );
      return;
    }
    if (!meetsSignupPasswordRequirements(password)) {
      setError(
        "Use 8–128 characters, including a lowercase letter, an uppercase letter, a number, and a special character.",
      );
      return;
    }
    if (password !== confirmation) {
      setError("The passwords do not match.");
      return;
    }
    clearFeedback();
    setBusy(true);
    try {
      const signupEmail = email.trim();
      await auth.signup(signupEmail, username, password);
      setPendingSignupEmail(signupEmail);
      setSignupCode("");
      startResendCountdown();
      setMessage(SIGNUP_CODE_NOTICE);
      setPassword("");
      setConfirmation("");
    } catch (cause) {
      setError(
        cause instanceof ApiNetworkError && cause.statusCode === 409
          ? "That username is unavailable. Choose another one."
          : getApiMessage(cause, "Could not start signup right now."),
      );
    } finally {
      setBusy(false);
    }
  }

  function startResendCountdown() {
    setResendDeadline(Date.now() + SIGNUP_RESEND_DELAY_MS);
    setResendSeconds(SIGNUP_RESEND_DELAY_MS / 1000);
  }

  async function resendSignupCode() {
    if (busy || !pendingSignupEmail || Date.now() < resendDeadline) return;
    clearFeedback();
    setBusy(true);
    try {
      await auth.resendSignupCode(pendingSignupEmail);
      startResendCountdown();
      setSignupCode("");
      setMessage(
        "If another code can be sent, check your inbox for the latest code.",
      );
    } catch (cause) {
      setError(
        getApiMessage(cause, "Could not request another code. Try again."),
      );
    } finally {
      setBusy(false);
    }
  }

  async function verifySignupCode(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy || !pendingSignupEmail || !SIGNUP_CODE.test(signupCode)) return;
    clearFeedback();
    setBusy(true);
    try {
      await auth.verifySignupCode(pendingSignupEmail, signupCode);
      setPendingSignupEmail("");
      setSignupCode("");
      navigate("/login", { replace: true });
    } catch (cause) {
      if (cause instanceof ApiNetworkError && cause.statusCode === 400) {
        setError(
          "That code is invalid or expired. Try again or request a new code.",
        );
      } else if (cause instanceof ApiNetworkError && cause.statusCode === 409) {
        const body = cause.responseBody as { code?: string } | undefined;
        setError(
          body?.code === "GOOGLE_IDENTITY_ALREADY_LINKED"
            ? "That Google account is already linked. Sign in with your Rafiq password."
            : "That username is no longer available.",
        );
      } else {
        setError(
          getApiMessage(cause, "Could not verify your email right now."),
        );
      }
    } finally {
      setBusy(false);
    }
  }

  async function submitMfa(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;
    clearFeedback();
    setBusy(true);
    try {
      await auth.verifyMfa(code.trim());
      onSessionChange();
      navigate(afterSignIn, { replace: true });
    } catch (cause) {
      setError(
        getApiMessage(
          cause,
          "That code was not accepted. The sign-in challenge may have expired.",
        ),
      );
    } finally {
      setBusy(false);
    }
  }

  async function submitGoogleLink(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy || !signedIn) return;
    clearFeedback();
    setBusy(true);
    try {
      await auth.linkGoogleAccount();
      navigate(requestedNext, { replace: true });
    } catch (cause) {
      setError(
        cause instanceof ApiNetworkError && cause.statusCode === 400
          ? "This linking request expired or belongs to a different account. Start again with Continue with Google."
          : cause instanceof ApiNetworkError && cause.statusCode === 409
            ? "That Google account is already linked."
            : getApiMessage(cause, "Could not link your Google account."),
      );
    } finally {
      setBusy(false);
    }
  }

  async function submitSecurityAction(
    event: FormEvent<HTMLFormElement>,
    action: () => Promise<void>,
  ) {
    event.preventDefault();
    if (busy) return;
    clearFeedback();
    setBusy(true);
    try {
      await action();
    } catch (cause) {
      setError(
        getApiMessage(cause, "Could not complete this security change."),
      );
    } finally {
      setBusy(false);
    }
  }

  async function beginEnrollment(
    currentPassword: string,
    replacement = false,
    proofCode = "",
  ) {
    const result = replacement
      ? await auth.startTotpReplacement(currentPassword, proofCode)
      : await auth.startTotpEnrollment(currentPassword);
    setSetup(result);
    setCode("");
    setSecurityStep(replacement ? "replace-setup" : "setup");
    setError("");
  }

  async function finishEnrollment(replacement = false) {
    const result = replacement
      ? await auth.confirmTotpReplacement(code)
      : await auth.confirmTotpEnrollment(code);
    setRecoveryCodes(result.recoveryCodes);
    setSavedCodes(false);
    setMfaEnabled(true);
    setSecurityStep("codes");
    setSetup(null);
  }

  async function finishCodes() {
    setRecoveryCodes([]);
    setSavedCodes(false);
    setSecurityStep("overview");
    setMessage("Your account security settings have been updated.");
  }

  async function signOut() {
    try {
      await auth.logout();
      onSessionChange();
      navigate("/login", { replace: true });
    } catch (cause) {
      setError(getApiMessage(cause, "Could not sign out right now."));
    }
  }

  if (confirmGoogleLink) {
    return (
      <PublicShell active="signin" locale={locale}>
        <div className="rx-form-card">
          <Heading
            eyebrow="ACCOUNT SECURITY"
            title="Link your Google account"
            text="Link the Google account you just verified so you can use it to sign in to Rafiq."
          />
          {error && <Notice error>{error}</Notice>}
          {sessionStatus === "signed-out" ? (
            <Link className="rx-switch-link" to="/login?google=existing">
              Sign in to continue
            </Link>
          ) : (
            <form className="rx-form" onSubmit={submitGoogleLink}>
              <ActionButton loading={busy} disabled={!signedIn}>
                Link Google account
              </ActionButton>
              <Link className="rx-switch-link" to={requestedNext}>
                Skip for now
              </Link>
            </form>
          )}
        </div>
      </PublicShell>
    );
  }

  if (view === "admin-enrollment") {
    return (
      <PublicShell active="signin" locale={locale}>
        <AdminMfaEnrollment
          googleSignIn={googleResult === "continue"}
          requestedNext={afterSignIn}
          onSessionChange={onSessionChange}
        />
      </PublicShell>
    );
  }

  if (view === "security") {
    if (sessionStatus === "loading") {
      return (
        <main className="rx-app">
          <div className="rx-app-canvas">
            <section className="rx-settings">
              <Heading
                eyebrow="ACCOUNT"
                title="Checking your session…"
                text="Loading your private account security settings."
              />
            </section>
          </div>
        </main>
      );
    }
    if (!signedIn) {
      return (
        <main className="rx-app">
          <div className="rx-app-canvas">
            <section className="rx-settings">
              <Heading
                eyebrow="ACCOUNT"
                title="Sign in to continue"
                text="Account security is only available after signing in."
              />
              <Link className="rx-button primary" to="/login">
                Sign in
              </Link>
            </section>
          </div>
        </main>
      );
    }
    return (
      <AccountSecurity
        account={account}
        sessionStatus={sessionStatus}
        isAdmin={isAdmin}
        mfaEnabled={mfaEnabled}
        securityStep={securityStep}
        setSecurityStep={setSecurityStep}
        setup={setup}
        setSetup={setSetup}
        recoveryCodes={recoveryCodes}
        setMfaEnabled={setMfaEnabled}
        setRecoveryCodes={setRecoveryCodes}
        savedCodes={savedCodes}
        setSavedCodes={setSavedCodes}
        code={code}
        setCode={setCode}
        message={message}
        error={error}
        busy={busy}
        setError={setError}
        submitAction={submitSecurityAction}
        beginEnrollment={beginEnrollment}
        finishEnrollment={finishEnrollment}
        finishCodes={finishCodes}
        signOut={signOut}
        refreshSession={onSessionChange}
      />
    );
  }

  return (
    <PublicShell
      active={view === "signup" ? "signup" : "signin"}
      locale={locale}
    >
      <div className={`rx-form-card ${view === "signup" ? "signup" : ""}`}>
        {view === "signup" && pendingSignupEmail ? (
          <>
            <Heading
              eyebrow="EMAIL VERIFICATION"
              title="Verify your email"
              text={`Enter the six-digit code for ${pendingSignupEmail}.`}
            />
            {error && <Notice error>{error}</Notice>}
            {message && <Notice>{message}</Notice>}
            <form className="rx-form" onSubmit={verifySignupCode}>
              <SignupCodeField value={signupCode} onChange={setSignupCode} />
              <ActionButton
                loading={busy}
                disabled={!SIGNUP_CODE.test(signupCode)}
              >
                Verify email
              </ActionButton>
              <button
                className="rx-button secondary wide"
                type="button"
                disabled={busy || resendSeconds > 0}
                onClick={resendSignupCode}
              >
                Resend code{resendSeconds > 0 ? ` in ${resendSeconds}s` : ""}
              </button>
              <button
                className="rx-button secondary wide"
                type="button"
                disabled={busy}
                onClick={() => {
                  setPendingSignupEmail("");
                  setSignupCode("");
                  clearFeedback();
                }}
              >
                Change email address
              </button>
            </form>
          </>
        ) : view === "signup" ? (
          <>
            <Heading
              eyebrow="JOIN YOUR CLASS"
              title="Make room for better study days."
              text="One account, from your first sheet to your final exam."
            />
            {error && <Notice error>{error}</Notice>}
            {message && <Notice>{message}</Notice>}
            {googleContinuation &&
              googleSignup?.email?.toLowerCase() ===
                email.trim().toLowerCase() && (
                <Notice>
                  Google filled in your email. Use the Rafiq verification code
                  to link it.
                </Notice>
              )}
            {googleContinuation && googleSignup && !googleSignup.email && (
              <Notice error>
                Your Google signup has expired. Go back to sign in to try again,
                or enter your email below.
              </Notice>
            )}
            <form className="rx-form" onSubmit={submitSignup}>
              <div className="rx-field">
                <label htmlFor="signup-email">University email</label>
                <span className="rx-input">
                  <input
                    id="signup-email"
                    type="email"
                    autoComplete="email"
                    maxLength={254}
                    required
                    value={email}
                    disabled={googleContinuation && googleSignup === null}
                    onChange={(event) => setEmail(event.target.value)}
                    placeholder="you@gmail.com or you@university.edu.eg"
                    aria-describedby="signup-email-help"
                  />
                </span>
                <small id="signup-email-help">
                  Use Gmail, Outlook/Hotmail/Live, Yahoo, iCloud, Proton, or a
                  university address ending in .edu.eg.
                </small>
              </div>
              <label className="rx-field">
                <span>Username</span>
                <span className="rx-input">
                  <input
                    autoComplete="username"
                    minLength={3}
                    maxLength={30}
                    pattern="[A-Za-z][A-Za-z0-9_]{2,29}"
                    required
                    value={username}
                    onChange={(event) => setUsername(event.target.value)}
                    placeholder="youssef_r"
                  />
                </span>
                <small>
                  3–30 characters; start with a letter and use letters, numbers,
                  or underscores.
                </small>
              </label>
              <Password
                label="Password"
                value={password}
                onChange={setPassword}
                autoComplete="new-password"
                showRequirements
              />
              <Password
                label="Confirm password"
                value={confirmation}
                onChange={setConfirmation}
                autoComplete="new-password"
              />
              <ActionButton
                loading={busy}
                disabled={
                  (googleContinuation && googleSignup === null) ||
                  !email ||
                  !username ||
                  !isSupportedSignupEmail(email) ||
                  !meetsSignupPasswordRequirements(password) ||
                  password !== confirmation
                }
              >
                Create account <span aria-hidden="true">→</span>
              </ActionButton>
            </form>
            <p className="rx-switch">
              Already have an account?{" "}
              <Link className="rx-switch-link" to="/login">
                Sign in
              </Link>
            </p>
          </>
        ) : view === "mfa" ? (
          <>
            <div className="rx-shield-orbit">
              <span>◈</span>
              <i />
              <i />
              <i />
            </div>
            <Heading
              eyebrow="TWO-STEP VERIFICATION"
              title="One quick check."
              text="Enter the six-digit code from your authenticator app, or use one unused recovery code."
            />
            {error && <Notice error>{error}</Notice>}
            <form className="rx-form" onSubmit={submitMfa}>
              <label className="rx-field">
                <span>Authenticator or recovery code</span>
                <span className="rx-input">
                  <input
                    required
                    autoComplete="one-time-code"
                    inputMode="text"
                    value={code}
                    onChange={(event) => setCode(event.target.value.trim())}
                    maxLength={22}
                  />
                </span>
              </label>
              <ActionButton loading={busy} disabled={!code}>
                Verify and continue <span aria-hidden="true">→</span>
              </ActionButton>
            </form>
            <p className="rx-switch">
              <button
                className="rx-text-button"
                onClick={() => navigate("/login", { replace: true })}
              >
                Return to sign in
              </button>
            </p>
          </>
        ) : (
          <>
            <Heading
              eyebrow="WELCOME BACK"
              title="Pick up where you left off."
              text="Your classes, notes, and people are waiting."
            />
            {googleResult === "existing" && (
              <Notice>
                Sign in with your Rafiq password to link your Google account.
              </Notice>
            )}
            {googleResult === "unavailable" && (
              <Notice error>
                Google sign-in could not continue. Try again or use your Rafiq
                password.
              </Notice>
            )}
            {error && <Notice error>{error}</Notice>}
            <form className="rx-form" onSubmit={submitLogin}>
              <label className="rx-field">
                <span>Email</span>
                <span className="rx-input">
                  <input
                    type="email"
                    autoComplete="username"
                    maxLength={254}
                    required
                    value={email}
                    onChange={(event) => setEmail(event.target.value)}
                    placeholder="you@university.edu"
                  />
                </span>
              </label>
              <Password value={password} onChange={setPassword} />
              <ActionButton loading={busy} disabled={!email || !password}>
                Sign in <span aria-hidden="true">→</span>
              </ActionButton>
            </form>
            <div className="rx-providers">
              <div className="rx-provider-divider" aria-hidden="true">
                or
              </div>
              <button
                type="button"
                disabled={!googleSignup?.authorizationUrl}
                onClick={() => {
                  if (googleSignup?.authorizationUrl) {
                    window.location.assign(googleSignup.authorizationUrl);
                  }
                }}
              >
                <b aria-hidden="true">G</b>
                <span>Continue with Google</span>
              </button>
              {googleSignup !== null && !googleSignup.authorizationUrl && (
                <small>Google sign-in is currently unavailable.</small>
              )}
            </div>
            <p className="rx-switch">
              New to Rafiq?{" "}
              <Link className="rx-switch-link" to="/signup">
                Create your account
              </Link>
            </p>
            <div className="rx-trust">
              <span>⌑</span>
              <p>
                <b>Your account stays yours.</b>
                <small>
                  Private notes and solutions are never visible to classmates.
                </small>
              </p>
            </div>
          </>
        )}
      </div>
    </PublicShell>
  );
}

function AdminMfaEnrollment({
  googleSignIn,
  requestedNext,
  onSessionChange,
}: {
  googleSignIn: boolean;
  requestedNext: string;
  onSessionChange: () => void;
}) {
  const navigate = useNavigate();
  const [step, setStep] = useState<"start" | "setup" | "codes">("start");
  const [currentPassword, setCurrentPassword] = useState("");
  const [code, setCode] = useState("");
  const [setup, setSetup] = useState<EnrollmentSetup | null>(null);
  const [recoveryCodes, setRecoveryCodes] = useState<readonly string[]>([]);
  const [savedCodes, setSavedCodes] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  async function start(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;
    setBusy(true);
    setError("");
    try {
      const enrollment = googleSignIn
        ? await auth.startGoogleRequiredMfaEnrollment()
        : await auth.startRequiredMfaEnrollment(currentPassword);
      setSetup(enrollment);
      setCurrentPassword("");
      setStep("setup");
    } catch (cause) {
      setError(getApiMessage(cause, "Could not start authenticator setup."));
    } finally {
      setBusy(false);
    }
  }

  async function confirm(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (busy) return;
    setBusy(true);
    setError("");
    try {
      const result = await auth.confirmRequiredMfaEnrollment(code);
      setRecoveryCodes(result.recoveryCodes);
      setSavedCodes(false);
      setStep("codes");
    } catch (cause) {
      setError(
        getApiMessage(
          cause,
          "That code was not accepted. Check it and try again.",
        ),
      );
    } finally {
      setBusy(false);
    }
  }

  function finish() {
    onSessionChange();
    navigate(requestedNext, { replace: true });
  }

  return (
    <div className="rx-form-card">
      {step === "start" && (
        <>
          <Heading
            eyebrow="ADMINISTRATOR SECURITY"
            title="Set up your authenticator."
            text={
              googleSignIn
                ? "Administrator accounts must enable two-step verification before entering Rafiq."
                : "Administrator accounts must enable two-step verification before entering Rafiq. Confirm your password to continue."
            }
          />
          {error && <Notice error>{error}</Notice>}
          <form className="rx-form" onSubmit={(event) => void start(event)}>
            {!googleSignIn && (
              <Password
                label="Confirm your password"
                value={currentPassword}
                onChange={setCurrentPassword}
              />
            )}
            <ActionButton
              loading={busy}
              disabled={!googleSignIn && !currentPassword}
            >
              Continue to setup →
            </ActionButton>
          </form>
          <p className="rx-switch">
            <button
              className="rx-text-button"
              type="button"
              onClick={() => navigate("/login", { replace: true })}
            >
              Return to sign in
            </button>
          </p>
        </>
      )}

      {step === "setup" && (
        <>
          <Heading
            eyebrow="CONNECT YOUR APP"
            title="Add your authenticator."
            text="In your authenticator app, choose to enter a setup key manually. Keep this key private."
          />
          {error && <Notice error>{error}</Notice>}
          {setup && (
            <EnrollmentSetupPanel
              setup={setup}
              onRestart={() => {
                setSetup(null);
                setCode("");
                setError("");
                setStep("start");
              }}
            />
          )}
          <Notice>
            Your authenticator app creates a new six-digit code about every 30
            seconds.
          </Notice>
          <form className="rx-form" onSubmit={(event) => void confirm(event)}>
            <label className="rx-field">
              <span>Six-digit authenticator code</span>
              <span className="rx-input">
                <input
                  required
                  inputMode="numeric"
                  autoComplete="one-time-code"
                  value={code}
                  maxLength={6}
                  onChange={(event) =>
                    setCode(event.target.value.replace(/\D/g, "").slice(0, 6))
                  }
                />
              </span>
            </label>
            <ActionButton loading={busy} disabled={code.length !== 6}>
              Verify and protect account →
            </ActionButton>
          </form>
        </>
      )}

      {step === "codes" && (
        <>
          <Heading
            eyebrow="ONE-TIME RECOVERY CODES"
            title="Save these before continuing."
            text="Each code can be used once if you lose access to your authenticator. They will not be shown again."
          />
          <Notice>
            Store these somewhere private and separate from your phone.
          </Notice>
          <div className="rx-codes">
            <header>
              <span>RAFIQ RECOVERY CODES</span>
              <small>Keep private</small>
            </header>
            <div aria-label="Recovery codes">
              {recoveryCodes.map((recoveryCode) => (
                <code key={recoveryCode}>{recoveryCode}</code>
              ))}
            </div>
          </div>
          <label className="rx-check">
            <input
              type="checkbox"
              checked={savedCodes}
              onChange={(event) => setSavedCodes(event.target.checked)}
            />
            <span>I have saved these recovery codes somewhere safe.</span>
          </label>
          <button
            className="rx-button primary wide"
            type="button"
            disabled={!savedCodes}
            onClick={finish}
          >
            Continue to Rafiq →
          </button>
        </>
      )}
    </div>
  );
}

function AccountSecurity(props: {
  account: AuthSession | null;
  sessionStatus: BrowserSessionStatus;
  isAdmin: boolean;
  mfaEnabled: boolean;
  securityStep: SecurityStep;
  setSecurityStep: (step: SecurityStep) => void;
  setup: EnrollmentSetup | null;
  setSetup: (setup: EnrollmentSetup | null) => void;
  recoveryCodes: readonly string[];
  setRecoveryCodes: (codes: readonly string[]) => void;
  savedCodes: boolean;
  setSavedCodes: (saved: boolean) => void;
  code: string;
  setCode: (code: string) => void;
  message: string;
  error: string;
  busy: boolean;
  setError: (error: string) => void;
  submitAction: (
    event: FormEvent<HTMLFormElement>,
    action: () => Promise<void>,
  ) => Promise<void>;
  beginEnrollment: (
    password: string,
    replacement?: boolean,
    code?: string,
  ) => Promise<void>;
  finishEnrollment: (replacement?: boolean) => Promise<void>;
  finishCodes: () => Promise<void>;
  signOut: () => Promise<void>;
  refreshSession: () => void;
  setMfaEnabled?: (enabled: boolean) => void;
}) {
  const { isDark, toggleTheme } = useAppConfig();
  const navigate = useNavigate();
  const [currentPassword, setCurrentPassword] = useState("");
  const [proof, setProof] = useState("");
  const [recoveryMode, setRecoveryMode] = useState(false);
  const [copied, setCopied] = useState(false);
  const [downloaded, setDownloaded] = useState(false);
  const [codeFeedback, setCodeFeedback] = useState("");
  const step = props.securityStep;
  const setupReplacement = step === "replace-setup";
  const isAdmin = props.isAdmin;
  async function saveCodes() {
    try {
      await navigator.clipboard.writeText(props.recoveryCodes.join("\n"));
      setCopied(true);
      setDownloaded(false);
      setCodeFeedback("Recovery codes copied to clipboard.");
      props.setError("");
    } catch {
      setCodeFeedback("");
      props.setError(
        "Clipboard access is unavailable. Select and copy the codes manually.",
      );
    }
  }

  async function downloadCodes() {
    try {
      const url = URL.createObjectURL(
        new Blob([props.recoveryCodes.join("\n")], { type: "text/plain" }),
      );
      const link = document.createElement("a");
      link.href = url;
      link.download = "rafiq-recovery-codes.txt";
      link.click();
      window.setTimeout(() => URL.revokeObjectURL(url), 1000);
      setDownloaded(true);
      setCopied(false);
      setCodeFeedback("Recovery codes download started.");
      props.setError("");
    } catch {
      setCodeFeedback("");
      props.setError("Could not start the recovery codes download.");
    }
  }

  async function regen(event: FormEvent<HTMLFormElement>) {
    await props.submitAction(event, async () => {
      const result: RecoveryCodesResponse = await auth.regenerateRecoveryCodes(
        currentPassword,
        proof,
      );
      props.setRecoveryCodes(result.recoveryCodes);
      props.setSavedCodes(false);
      props.setSecurityStep("codes");
    });
  }

  async function disable(event: FormEvent<HTMLFormElement>) {
    await props.submitAction(event, async () => {
      await auth.disableTotp(currentPassword, proof);
      props.setMfaEnabled?.(false);
      props.setSecurityStep("overview");
      props.setError("");
      setProof("");
      setCurrentPassword("");
    });
  }

  async function start(event: FormEvent<HTMLFormElement>, replacement = false) {
    await props.submitAction(event, () =>
      props.beginEnrollment(currentPassword, replacement, proof),
    );
  }

  async function confirm(event: FormEvent<HTMLFormElement>) {
    await props.submitAction(event, () =>
      props.finishEnrollment(setupReplacement),
    );
  }

  return (
    <main className={`rx-app ${isDark ? "night" : ""}`}>
      <div className="rx-app-canvas">
        <header className="rx-app-header">
          <Link className="rx-brand" to="/">
            <img
              src={`/brand/rafiq-nav-${isDark ? "dark" : "light"}-ltr.svg`}
              alt="Rafiq"
            />
          </Link>
          <nav aria-label="Your Rafiq account">
            <Link to="/resources">Study</Link>
            <Link to="/chat">Chat</Link>
          </nav>
          <div className="rx-app-actions">
            <button
              className="rx-theme"
              onClick={toggleTheme}
              aria-label="Switch color theme"
            >
              {isDark ? "☼" : "◐"}
            </button>
            <button className="rx-avatar" aria-label="Signed-in account">
              {props.account?.username.slice(0, 2).toUpperCase() || "YR"}
            </button>
            <button
              className="rx-text-button"
              onClick={() => void props.signOut()}
            >
              Sign out
            </button>
          </div>
        </header>
        <div className="rx-settings">
          <button className="rx-back" onClick={() => navigate("/resources")}>
            ‹ Back to Rafiq
          </button>
          <header className="rx-settings-title">
            <span>ACCOUNT</span>
            <h1>Security</h1>
            <p>Simple safeguards for your notes, classes, and community.</p>
          </header>
          {props.error && <Notice error>{props.error}</Notice>}
          {props.message && <Notice>{props.message}</Notice>}
          {step === "overview" && (
            <>
              <section className="rx-security-hero">
                <div className="rx-security-illustration">
                  <span>◈</span>
                  <i />
                  <i />
                  <i />
                </div>
                <div>
                  <span className={`rx-status ${props.mfaEnabled ? "on" : ""}`}>
                    {props.mfaEnabled ? "Protected" : "Available"}
                  </span>
                  <h2>Two-step verification</h2>
                  <p>
                    {isAdmin
                      ? "Administrator accounts must use an authenticator. You can replace it but cannot turn it off."
                      : props.mfaEnabled
                        ? "Your password and authenticator app protect your account together."
                        : "Add an authenticator app for an extra check when you sign in."}
                  </p>
                </div>
                <div className="rx-security-action">
                  {isAdmin ? (
                    props.mfaEnabled ? (
                      <>
                        <span className="rx-locked">
                          ♙ Required for administrators
                        </span>
                        <small>Administrators cannot turn MFA off.</small>
                        <button
                          className="rx-button secondary"
                          onClick={() => {
                            setCurrentPassword("");
                            setProof("");
                            props.setSecurityStep("replace");
                          }}
                        >
                          Replace authenticator
                        </button>
                      </>
                    ) : (
                      <>
                        <span className="rx-locked">
                          ♙ Required for administrators
                        </span>
                        <small>
                          Set up an authenticator to protect this administrator
                          account.
                        </small>
                        <button
                          className="rx-button primary"
                          onClick={() => {
                            setCurrentPassword("");
                            props.setSecurityStep("enable");
                          }}
                        >
                          Set up now →
                        </button>
                      </>
                    )
                  ) : props.mfaEnabled ? (
                    <button
                      className="rx-button secondary"
                      onClick={() => props.setSecurityStep("disable")}
                    >
                      Turn off
                    </button>
                  ) : (
                    <button
                      className="rx-button primary"
                      onClick={() => {
                        setCurrentPassword("");
                        props.setSecurityStep("enable");
                      }}
                    >
                      Set up now →
                    </button>
                  )}
                </div>
              </section>
              <div className="rx-security-list">
                <article>
                  <span className="rx-setting-icon teal">⌑</span>
                  <div>
                    <h3>Recovery codes</h3>
                    <p>
                      One-time backup codes. A new set replaces the old one.
                    </p>
                  </div>
                  <button
                    className="rx-button secondary"
                    disabled={!props.mfaEnabled}
                    onClick={() => {
                      setCurrentPassword("");
                      setProof("");
                      props.setSecurityStep("regenerate");
                    }}
                  >
                    Generate new codes
                  </button>
                </article>
                <article>
                  <span className="rx-setting-icon gold">◈</span>
                  <div>
                    <h3>Authenticator app</h3>
                    <p>
                      Move MFA to a new phone without leaving your account
                      unprotected during setup.
                    </p>
                  </div>
                  <button
                    className="rx-button secondary"
                    disabled={!props.mfaEnabled}
                    onClick={() => {
                      setCurrentPassword("");
                      setProof("");
                      props.setSecurityStep("replace");
                    }}
                  >
                    Replace authenticator
                  </button>
                </article>
              </div>
            </>
          )}

          {step === "enable" && (
            <FlowCard
              title="Start with your password."
              eyebrow="CONFIRM IT’S YOU"
              body="We ask again before changing how you sign in."
            >
              <form className="rx-form" onSubmit={(event) => void start(event)}>
                <Password
                  label="Current password"
                  value={currentPassword}
                  onChange={setCurrentPassword}
                />
                <ActionButton loading={props.busy} disabled={!currentPassword}>
                  Continue →
                </ActionButton>
                <BackButton onClick={() => props.setSecurityStep("overview")} />
              </form>
            </FlowCard>
          )}

          {step === "setup" || setupReplacement ? (
            <FlowCard
              title={
                setupReplacement
                  ? "Your current authenticator stays active."
                  : "Connect your authenticator."
              }
              eyebrow={
                setupReplacement ? "REPLACE AUTHENTICATOR" : "CONNECT YOUR APP"
              }
              body="Use an authenticator app that supports time-based one-time passwords. Keep the setup value private."
            >
              {props.setup && (
                <>
                  <EnrollmentSetupPanel
                    setup={props.setup}
                    onRestart={() => {
                      props.setSetup(null);
                      props.setCode("");
                      setCurrentPassword("");
                      setProof("");
                      setRecoveryMode(false);
                      props.setSecurityStep(
                        setupReplacement ? "replace" : "enable",
                      );
                    }}
                  />
                  <Notice>
                    Keep the setup key private. It is the secret used to
                    generate your codes.
                  </Notice>
                </>
              )}
              <form
                className="rx-form"
                onSubmit={(event) => void confirm(event)}
              >
                <label className="rx-field">
                  <span>Six-digit code</span>
                  <span className="rx-input">
                    <input
                      required
                      inputMode="numeric"
                      autoComplete="one-time-code"
                      value={props.code}
                      maxLength={6}
                      onChange={(event) =>
                        props.setCode(
                          event.target.value.replace(/\D/g, "").slice(0, 6),
                        )
                      }
                    />
                  </span>
                </label>
                <ActionButton
                  loading={props.busy}
                  disabled={props.code.length !== 6}
                >
                  {setupReplacement
                    ? "Confirm replacement"
                    : "Enable two-step verification"}{" "}
                  →
                </ActionButton>
                <BackButton onClick={() => props.setSecurityStep("overview")} />
              </form>
            </FlowCard>
          ) : null}

          {step === "regenerate" || step === "replace" || step === "disable" ? (
            <FlowCard
              title={
                step === "regenerate"
                  ? "The old set will stop working."
                  : step === "replace"
                    ? "Prove it’s you first."
                    : "Confirm this security change."
              }
              eyebrow={
                step === "regenerate"
                  ? "NEW RECOVERY CODES"
                  : step === "replace"
                    ? "REPLACE AUTHENTICATOR"
                    : "TURN OFF MFA"
              }
              body="Confirm your current password and a current authenticator code or unused recovery code."
            >
              <form
                className="rx-form"
                onSubmit={(event) =>
                  void (step === "regenerate"
                    ? regen(event)
                    : step === "replace"
                      ? start(event, true)
                      : disable(event))
                }
              >
                <Password
                  label="Current password"
                  value={currentPassword}
                  onChange={setCurrentPassword}
                />
                <label className="rx-field">
                  <span>
                    {recoveryMode
                      ? "Unused recovery code"
                      : "Authenticator code"}
                  </span>
                  <span className="rx-input">
                    <input
                      required
                      value={proof}
                      maxLength={recoveryMode ? 22 : 6}
                      inputMode={recoveryMode ? "text" : "numeric"}
                      onChange={(event) => setProof(event.target.value)}
                    />
                  </span>
                </label>
                <button
                  className="rx-text-button"
                  type="button"
                  onClick={() => {
                    setRecoveryMode((enabled) => !enabled);
                    setProof("");
                  }}
                >
                  {recoveryMode
                    ? "Use authenticator code"
                    : "Use a recovery code"}
                </button>
                {step === "regenerate" && (
                  <label className="rx-check">
                    <input
                      type="checkbox"
                      checked={props.savedCodes}
                      onChange={(event) =>
                        props.setSavedCodes(event.target.checked)
                      }
                    />
                    <span>
                      I understand the current recovery codes will stop working.
                    </span>
                  </label>
                )}
                <ActionButton
                  loading={props.busy}
                  disabled={
                    !currentPassword ||
                    !proof ||
                    (step === "regenerate" && !props.savedCodes)
                  }
                  kind={step === "disable" ? "danger" : "primary"}
                >
                  {step === "regenerate"
                    ? "Generate new codes"
                    : step === "replace"
                      ? "Continue to new authenticator"
                      : "Turn off two-step verification"}{" "}
                  →
                </ActionButton>
                <BackButton onClick={() => props.setSecurityStep("overview")} />
              </form>
            </FlowCard>
          ) : null}

          {step === "codes" && (
            <FlowCard
              title="Save these now."
              eyebrow="RECOVERY CODES"
              body="These codes are shown only once. Each code can be used one time to sign in."
            >
              <Notice>
                Store these somewhere private and separate from your phone.
                Leave this screen only after saving them.
              </Notice>
              <div className="rx-codes">
                <header>
                  <span>RAFIQ RECOVERY CODES</span>
                  <small>Keep private</small>
                </header>
                <div>
                  {props.recoveryCodes.map((recoveryCode) => (
                    <code key={recoveryCode}>{recoveryCode}</code>
                  ))}
                </div>
                <footer>
                  <button
                    className="rx-button secondary"
                    type="button"
                    onClick={() => void saveCodes()}
                  >
                    {copied ? "✓ Copied" : "Copy codes"}
                  </button>
                  <button
                    className="rx-button secondary"
                    type="button"
                    onClick={() => void downloadCodes()}
                  >
                    {downloaded ? "✓ Download started" : "Download"}
                  </button>
                </footer>
              </div>
              {codeFeedback && (
                <p className="rx-action-feedback" role="status">
                  <span aria-hidden="true">✓</span>
                  {codeFeedback}
                </p>
              )}
              <label className="rx-check">
                <input
                  type="checkbox"
                  checked={props.savedCodes}
                  onChange={(event) =>
                    props.setSavedCodes(event.target.checked)
                  }
                />
                <span>I saved these codes somewhere safe.</span>
              </label>
              <button
                className="rx-button primary wide"
                type="button"
                disabled={!props.savedCodes}
                onClick={() => void props.finishCodes()}
              >
                Finish →
              </button>
            </FlowCard>
          )}

          <div className="rx-security-session">
            <b>Secure browser session</b>
            <p>
              Rafiq uses server-managed sessions and CSRF protection.
              Authentication tokens are not stored in browser storage.
            </p>
          </div>
        </div>
      </div>
    </main>
  );
}

function FlowCard({
  children,
  eyebrow,
  title,
  body,
}: {
  children: React.ReactNode;
  eyebrow: string;
  title: string;
  body: string;
}) {
  return (
    <section className="rx-flow-card">
      <aside>
        <div className="rx-flow-lantern">
          <img src="/brand/rafiq-mark-light-flat.svg" alt="" />
        </div>
        <span>ACCOUNT SECURITY</span>
        <small>Your current sign-in remains active while you finish.</small>
      </aside>
      <div>
        <Heading eyebrow={eyebrow} title={title} text={body} />
        {children}
      </div>
    </section>
  );
}

function BackButton({ onClick }: { onClick: () => void }) {
  return (
    <button className="rx-text-button" type="button" onClick={onClick}>
      ‹ Back to security
    </button>
  );
}
