import { useEffect, useRef, useState } from "react";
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

export function useProjectInvitations(
  userId: string | undefined,
  onProjectsOverview: boolean,
) {
  const [list, setList] = useState<InvitationList>();
  const [reload, setReload] = useState(0);
  const responseVersion = useRef(0);
  const retry = () => setReload((value) => value + 1);

  useEffect(() => {
    if (!userId) {
      setList(undefined);
      return;
    }
    let current = true;
    const version = responseVersion.current;
    void projectsApi.listInvitations().then(
      (items) => {
        if (current && version === responseVersion.current) {
          setList({ userId, items, failed: false });
        }
      },
      () => {
        if (current && version === responseVersion.current) {
          setList((previous) => ({
            userId,
            items: previous?.userId === userId ? previous.items : [],
            failed: true,
          }));
        }
      },
    );
    return () => {
      current = false;
    };
  }, [userId, onProjectsOverview, reload]);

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
