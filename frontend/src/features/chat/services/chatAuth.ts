import { useMemo } from "react";
import { AuthSessionService } from "../../../services/AuthSessionService";
import { ApiNetworkError } from "../../../services/HttpClient";
import { useBrowserSession } from "../../auth/useBrowserSession";

export interface ChatUser {
  readonly userId: string;
  readonly username: string;
  readonly roleCodes: readonly string[];
}

export interface ChatSessionState {
  readonly user: ChatUser | null;
  readonly isLoading: boolean;
}

const sessionService = new AuthSessionService();

/**
 * Fetches the current authenticated session via `GET /api/auth/session`
 * using the browser's `JSESSIONID` cookie (`credentials: "include"`).
 * Returns `null` when unauthenticated (401/403).
 */
export async function getCurrentSession(): Promise<ChatUser | null> {
  try {
    const session = await sessionService.getSession();
    return {
      userId: session.userId,
      username: session.username,
      roleCodes: session.roleCodes,
    };
  } catch (error: unknown) {
    if (
      error instanceof ApiNetworkError &&
      (error.statusCode === 401 || error.statusCode === 403)
    ) {
      return null;
    }
    throw error;
  }
}

/**
 * Consumes the app's existing `useBrowserSession()` hook so Class Chat
 * shares the real cookie-based session state.
 */
export function useChatSession(): ChatSessionState {
  const { status, account } = useBrowserSession();
  const user = useMemo<ChatUser | null>(
    () =>
      status === "signed-in" && account
        ? {
            userId: account.userId,
            username: account.username,
            roleCodes: account.roleCodes,
          }
        : null,
    [status, account],
  );
  return {
    isLoading: status === "loading",
    user,
  };
}

/** Default class context until class selection is wired in the frontend. */
export const DEFAULT_CLASS_ID = "11111111-1111-1111-1111-111111111111";

/** Known subject display names keyed by subject UUID. */
export const SUBJECT_NAMES: Record<string, string> = {
  "bbbb0001-0000-0000-0000-000000000001": "Algorithms",
  "bbbb0002-0000-0000-0000-000000000002": "Operating Systems",
  "bbbb0003-0000-0000-0000-000000000003": "Databases",
};
