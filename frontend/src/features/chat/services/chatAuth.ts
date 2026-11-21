import { createElement, useSyncExternalStore } from "react";

/*
 * Chat auth adapter.
 *
 * Audit result: the app signs in with a cookie session (AuthSessionService +
 * CSRF) and never exposes a bearer token, while the chat backend (dev profile)
 * only accepts the DevCurrentUserProvider tokens. Until real auth gives the
 * chat a token, this file provides a DEV FALLBACK.
 *
 * Everything below the "DEV FALLBACK" marker can be deleted in one step once a
 * real token exists: replace `getChatAuth` with the real provider.
 */

export interface ChatAuth {
  readonly token: string;
  readonly userId: string;
  readonly displayName: string;
}

export function authHeaders(auth: ChatAuth | null): Record<string, string> {
  return auth ? { Authorization: `Bearer ${auth.token}` } : {};
}

export function useChatAuth(): ChatAuth | null {
  return useSyncExternalStore(subscribe, getChatAuth, getChatAuth);
}

/* ======================= DEV FALLBACK (delete when real auth exists) ======================= */

const STORAGE_KEY = "rafiq_dev_token";

/** Mirrors backend DevSeedData + DevCurrentUserProvider. */
export const DEV_USERS = [
  {
    token: "dev-leader",
    userId: "aaaa0001-0000-0000-0000-000000000001",
    name: "Leader",
    role: "LEADER" as const,
  },
  {
    token: "dev-mod",
    userId: "aaaa0002-0000-0000-0000-000000000002",
    name: "Moderator",
    role: "MODERATOR" as const,
  },
  {
    token: "dev-member1",
    userId: "aaaa0003-0000-0000-0000-000000000003",
    name: "Member 1",
    role: null,
  },
  {
    token: "dev-member2",
    userId: "aaaa0004-0000-0000-0000-000000000004",
    name: "Member 2",
    role: null,
  },
  {
    token: "dev-outsider",
    userId: "aaaa0005-0000-0000-0000-000000000005",
    name: "Outsider",
    role: null,
  },
] as const;

const SWITCHER_LABELS: Record<string, string> = {
  "dev-leader": "dev-leader (Leader)",
  "dev-mod": "dev-mod (Moderator)",
  "dev-member1": "dev-member1 (Member)",
  "dev-member2": "dev-member2 (Member)",
  "dev-outsider": "dev-outsider (Not in class)",
};

/** Dev class context: no class selection exists in the frontend yet (DevSeedData.CLASS_1_ID). */
export const DEV_CLASS_ID = "11111111-1111-1111-1111-111111111111";

/** Dev subject names, from the DevSeedData constant names. */
export const DEV_SUBJECT_NAMES: Record<string, string> = {
  "bbbb0001-0000-0000-0000-000000000001": "Algorithms",
  "bbbb0002-0000-0000-0000-000000000002": "Operating Systems",
  "bbbb0003-0000-0000-0000-000000000003": "Databases",
};

export const isDevBuild = process.env.NODE_ENV !== "production";

const listeners = new Set<() => void>();
let cached: ChatAuth | null | undefined;

function subscribe(listener: () => void): () => void {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

function readToken(): string {
  try {
    const stored = window.sessionStorage.getItem(STORAGE_KEY);
    if (stored && DEV_USERS.some((user) => user.token === stored))
      return stored;
  } catch {
    /* ignore storage errors */
  }
  return "dev-leader";
}

export function getChatAuth(): ChatAuth | null {
  if (cached !== undefined) return cached;
  if (!isDevBuild) {
    cached = null;
    return cached;
  }
  const user =
    DEV_USERS.find((item) => item.token === readToken()) ?? DEV_USERS[0];
  cached = { token: user.token, userId: user.userId, displayName: user.name };
  return cached;
}

export function setDevToken(token: string): void {
  try {
    window.sessionStorage.setItem(STORAGE_KEY, token);
  } catch {
    /* ignore storage errors */
  }
  cached = undefined;
  listeners.forEach((listener) => listener());
}

/** Dev directory for names/roles of seeded users (backend messages carry only userId). */
export function devUserInfo(
  userId: string,
): { name: string; role: "LEADER" | "MODERATOR" | null } | undefined {
  const user = DEV_USERS.find((item) => item.userId === userId);
  return user ? { name: user.name, role: user.role } : undefined;
}

/** Dev-only user switcher. Renders nothing in production builds. */
export function DevUserSwitcher({ className }: { className?: string }) {
  const auth = useChatAuth();
  if (!isDevBuild) return null;
  return createElement(
    "label",
    { className },
    "Dev user ",
    createElement(
      "select",
      {
        value: auth?.token ?? "dev-leader",
        onChange: (event: { target: { value: string } }) =>
          setDevToken(event.target.value),
      },
      DEV_USERS.map((user) =>
        createElement(
          "option",
          { key: user.token, value: user.token },
          SWITCHER_LABELS[user.token],
        ),
      ),
    ),
  );
}
