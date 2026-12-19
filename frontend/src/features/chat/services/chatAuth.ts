import { useEffect, useMemo } from "react";
import { AuthSessionService } from "../../../services/AuthSessionService";
import { ApiNetworkError } from "../../../services/HttpClient";
import { useBrowserSession } from "../../auth/useBrowserSession";
import {
  clearChatCache,
  getCachedChatUser,
  setCachedChatUser,
} from "../chatCache";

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
  const cachedUser = getCachedChatUser();

  const liveUser = useMemo<ChatUser | null>(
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

  useEffect(() => {
    if (status === "signed-in" && liveUser) {
      setCachedChatUser(liveUser);
    } else if (status === "signed-out") {
      clearChatCache();
    }
  }, [status, liveUser]);

  if (status === "loading" && cachedUser) {
    return {
      isLoading: false,
      user: cachedUser,
    };
  }

  return {
    isLoading: status === "loading",
    user: liveUser,
  };
}
