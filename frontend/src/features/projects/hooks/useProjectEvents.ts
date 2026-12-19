import { Client } from "@stomp/stompjs";
import { useEffect, useState } from "react";
import { resolveChatWsUrl } from "../../chat/services/chatSocket";

type Notice =
  | { type: "INVITATIONS_CHANGED" }
  | { type: "PROJECT_CHANGED"; projectId: string }
  | { type: "TASKS_CHANGED"; projectId: string }
  | { type: "RECONNECTED" };

const listeners = new Set<(notice: Notice) => void>();

function notify(notice: Notice) {
  listeners.forEach((listener) => listener(notice));
}

export function useProjectSocket(userId: string | undefined): boolean {
  const [connectedUser, setConnectedUser] = useState<string>();

  useEffect(() => {
    if (!userId) return;
    let active = true;
    setConnectedUser(undefined);
    const client = new Client({
      brokerURL: resolveChatWsUrl(),
      heartbeatIncoming: 10_000,
      heartbeatOutgoing: 10_000,
      reconnectDelay: 5_000,
      onConnect: () => {
        if (!active) return;
        client.subscribe("/user/queue/project-events", (message) => {
          if (!active) return;
          try {
            const payload = JSON.parse(message.body) as {
              type?: string;
              projectId?: unknown;
            } | null;
            if (payload?.type === "INVITATIONS_CHANGED") {
              notify({ type: "INVITATIONS_CHANGED" });
            } else if (
              payload?.type === "PROJECT_CHANGED" &&
              typeof payload.projectId === "string"
            ) {
              notify({ type: "PROJECT_CHANGED", projectId: payload.projectId });
            } else if (
              payload?.type === "TASKS_CHANGED" &&
              typeof payload.projectId === "string"
            ) {
              notify({ type: "TASKS_CHANGED", projectId: payload.projectId });
            }
          } catch {
            // Ignore malformed notifications.
          }
        });
        setConnectedUser(userId);
        notify({ type: "RECONNECTED" });
      },
      onWebSocketClose: () => {
        if (active) setConnectedUser(undefined);
      },
      onStompError: () => {
        if (active) setConnectedUser(undefined);
      },
    });
    client.activate();
    return () => {
      active = false;
      void client.deactivate();
    };
  }, [userId]);

  return Boolean(userId && connectedUser === userId);
}

export function useProjectEventRevision(
  type: "INVITATIONS_CHANGED" | "PROJECT_CHANGED" | "TASKS_CHANGED",
  projectId?: string,
): number {
  const [revision, setRevision] = useState(0);
  useEffect(() => {
    const listener = (notice: Notice) => {
      if (
        notice.type === "RECONNECTED" ||
        (notice.type === type &&
          (notice.type === "INVITATIONS_CHANGED" ||
            !projectId ||
            projectId === notice.projectId))
      ) {
        setRevision((current) => current + 1);
      }
    };
    listeners.add(listener);
    return () => {
      listeners.delete(listener);
    };
  }, [type, projectId]);
  return revision;
}
