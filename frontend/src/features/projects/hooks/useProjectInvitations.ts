import { useEffect, useRef, useState } from "react";
import { useProjectEventRevision } from "./useProjectEvents";
import { projectsApi } from "../services/projectsApi";
import type {
  PendingProjectInvitation,
  ProjectInvitationAction,
} from "../services/projectsApi";

interface InvitationList {
  userId: string;
  items: readonly PendingProjectInvitation[];
  failed: boolean;
}

const INVITATION_REFRESH_MS = 5_000;

export function useProjectInvitations(
  userId: string | undefined,
  onProjectsOverview: boolean,
  socketConnected: boolean,
) {
  const [list, setList] = useState<InvitationList>();
  const [reload, setReload] = useState(0);
  const responseVersion = useRef(0);
  const eventRevision = useProjectEventRevision("INVITATIONS_CHANGED");
  const retry = () => setReload((value) => value + 1);

  useEffect(() => {
    if (!userId) {
      setList(undefined);
      return;
    }
    let current = true;
    let loading = false;

    async function refresh() {
      if (!userId || loading || document.visibilityState === "hidden") return;
      loading = true;
      const version = responseVersion.current;
      try {
        const items = await projectsApi.listInvitations();
        if (current && version === responseVersion.current) {
          setList({ userId, items, failed: false });
        }
      } catch {
        if (current && version === responseVersion.current) {
          setList((previous) => ({
            userId,
            items: previous?.userId === userId ? previous.items : [],
            failed: true,
          }));
        }
      } finally {
        loading = false;
      }
    }

    void refresh();
    const interval = socketConnected
      ? undefined
      : window.setInterval(refresh, INVITATION_REFRESH_MS);
    window.addEventListener("focus", refresh);
    document.addEventListener("visibilitychange", refresh);
    return () => {
      current = false;
      window.clearInterval(interval);
      window.removeEventListener("focus", refresh);
      document.removeEventListener("visibilitychange", refresh);
    };
  }, [userId, onProjectsOverview, reload, eventRevision, socketConnected]);

  async function respond(projectId: string, action: ProjectInvitationAction) {
    if (!userId) return;
    await projectsApi.respondToInvitation(projectId, action);
    responseVersion.current += 1;
    setList((previous) =>
      previous?.userId === userId
        ? {
            ...previous,
            items: previous.items.filter(
              (invitation) => invitation.projectId !== projectId,
            ),
          }
        : previous,
    );
    retry();
  }

  const currentList = list?.userId === userId ? list : undefined;
  return {
    items: currentList?.items ?? [],
    failed: currentList?.failed ?? false,
    respond,
    retry,
  };
}
