import { useCallback, useEffect, useState } from "react";
import { chatApi } from "../services/chatApi";
import type { ChatMessage } from "../types/chat.types";

interface PinnedResult {
  readonly roomId: string;
  readonly userId: string;
  readonly messages: readonly ChatMessage[];
  readonly error: boolean;
}

const EMPTY_PINS: readonly ChatMessage[] = [];

export function usePinnedAnnouncements(
  roomId: string | null,
  userId: string | null,
) {
  const [result, setResult] = useState<PinnedResult | null>(null);
  const [revision, setRevision] = useState(0);
  const refresh = useCallback(
    () => setRevision((previous) => previous + 1),
    [],
  );

  useEffect(() => {
    if (!roomId || !userId) {
      setResult(null);
      return;
    }

    let active = true;
    void chatApi.getPinned(roomId).then(
      (messages) => {
        if (active) setResult({ roomId, userId, messages, error: false });
      },
      () => {
        if (!active) return;
        setResult((previous) => ({
          roomId,
          userId,
          messages:
            previous?.roomId === roomId && previous.userId === userId
              ? previous.messages
              : EMPTY_PINS,
          error: true,
        }));
      },
    );
    return () => {
      active = false;
    };
  }, [roomId, userId, revision]);

  const current =
    result && result.roomId === roomId && result.userId === userId
      ? result
      : null;
  return {
    messages: current?.messages ?? EMPTY_PINS,
    error: current?.error ?? false,
    loading: Boolean(roomId && userId && !current),
    refresh,
  };
}
