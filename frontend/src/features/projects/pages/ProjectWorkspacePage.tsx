import { useEffect, useRef, useState } from "react";
import {
  Link,
  useNavigate,
  useParams,
  useSearchParams,
} from "react-router-dom";
import type { SupportedLocale } from "../../../config/env.config";
import { appPaths } from "../../../routing/appPaths";
import { ApiNetworkError } from "../../../services/HttpClient";
import { CollaboratorsModal } from "../components/CollaboratorsModal";
import { EditProjectModal } from "../components/EditProjectModal";
import { ProjectHeader } from "../components/ProjectHeader";
import type { ProjectAction, ProjectTab } from "../components/ProjectHeader";
import { ProjectWorkspaceDialog } from "../components/ProjectWorkspaceDialog";
import { ProjectDocsTab } from "../docs/ProjectDocsTab";
import { useProjectEventRevision } from "../hooks/useProjectEvents";
import { projectsApi } from "../services/projectsApi";
import type {
  ProjectDetail,
  UpdateProjectRequest,
} from "../services/projectsApi";
import { ProjectTasksTab } from "../tasks/ProjectTasksTab";
import styles from "./ProjectWorkspacePage.module.css";

interface Props {
  locale: SupportedLocale;
  userId?: string;
}

export function ProjectWorkspacePage({ locale, userId }: Props) {
  const { projectId } = useParams<{ projectId: string }>();
  if (!projectId || !userId) return null;
  return (
    <ProjectWorkspace
      key={`${userId}:${projectId}`}
      locale={locale}
      userId={userId}
      projectId={projectId}
    />
  );
}

function ProjectWorkspace({
  locale,
  userId,
  projectId,
}: Required<Props> & { projectId: string }) {
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const tab: ProjectTab = searchParams.get("tab") === "docs" ? "docs" : "tasks";
  const [project, setProject] = useState<ProjectDetail>();
  const [loadError, setLoadError] = useState<number>();
  const [reload, setReload] = useState(0);
  const liveRevision = useProjectEventRevision("PROJECT_CHANGED", projectId);
  const [dialog, setDialog] = useState<ProjectAction>();
  const [saving, setSaving] = useState(false);
  const [failure, setFailure] = useState<number>();
  const locked = useRef(false);
  const rtl = locale === "ar";
  const t = (en: string, ar: string) => (rtl ? ar : en);

  useEffect(() => {
    let current = true;
    void projectsApi.detail(projectId).then(
      (detail) => {
        if (current) {
          setProject(detail);
          setLoadError(undefined);
        }
      },
      (error: unknown) => {
        if (!current) return;
        const status = error instanceof ApiNetworkError ? error.statusCode : 0;
        setLoadError(status);
        if (status === 401 || status === 403 || status === 404) {
          setProject(undefined);
          setDialog(undefined);
        }
      },
    );
    return () => {
      current = false;
    };
  }, [projectId, reload, liveRevision]);

  function changeDialog(action?: ProjectAction) {
    setFailure(undefined);
    setDialog(action);
  }

  async function run(action: () => Promise<void>) {
    if (locked.current) return;
    locked.current = true;
    setSaving(true);
    setFailure(undefined);
    try {
      await action();
    } catch (error) {
      setFailure(error instanceof ApiNetworkError ? error.statusCode : 0);
    } finally {
      locked.current = false;
      setSaving(false);
    }
  }

  function update(request: UpdateProjectRequest) {
    return run(async () => {
      setProject(await projectsApi.update(projectId, request));
      setDialog(undefined);
    });
  }

  function finishRemoval(action: "delete" | "leave") {
    return run(async () => {
      if (action === "delete") await projectsApi.delete(projectId);
      else await projectsApi.removeMember(projectId, userId);
      navigate(appPaths.projects, { replace: true });
    });
  }

  function selectTab(nextTab: ProjectTab) {
    const nextParams = new URLSearchParams(searchParams);
    nextParams.set("tab", nextTab);
    setSearchParams(nextParams, { replace: true });
  }

  const actionError =
    failure === undefined
      ? ""
      : dialog === "leave" && failure === 409
        ? t(
            "Another owner must accept before you can leave.",
            "يجب أن يقبل مالك آخر الدعوة قبل المغادرة.",
          )
        : t(
            "Couldn’t complete this action. Try again.",
            "تعذّر تنفيذ الإجراء. حاول مرة أخرى.",
          );

  return (
    <main className={styles.workspace} dir={rtl ? "rtl" : "ltr"} lang={locale}>
      <Link to={appPaths.projects} className={styles.backLink}>
        {rtl ? "→" : "←"} {t("Back to Projects", "العودة إلى المشاريع")}
      </Link>
      {loadError !== undefined && (
        <div className={styles.notice}>
          <p role="alert">
            {loadError === 403 || loadError === 404
              ? t(
                  "This project is unavailable or you don’t have access.",
                  "المشروع غير متاح أو لا تملك صلاحية الوصول.",
                )
              : t("Couldn’t load the project.", "تعذّر تحميل المشروع.")}
          </p>
          <button
            type="button"
            className={styles.button}
            onClick={() => {
              setLoadError(undefined);
              setReload((value) => value + 1);
            }}
          >
            {t("Retry", "إعادة المحاولة")}
          </button>
        </div>
      )}
      {!project && loadError === undefined && (
        <p role="status">{t("Loading project…", "جارٍ تحميل المشروع…")}</p>
      )}
      {project && (
        <>
          <ProjectHeader
            project={project}
            locale={locale}
            tab={tab}
            onTabChange={selectTab}
            onAction={changeDialog}
            busy={saving && !dialog}
            error={dialog ? "" : actionError}
            onStatusChange={() =>
              void update({
                status: project.status === "ACTIVE" ? "COMPLETED" : "ACTIVE",
              })
            }
            t={t}
          />
          <div className={styles.tabPanel}>
            {tab === "docs" ? (
              <ProjectDocsTab projectId={projectId} />
            ) : (
              <ProjectTasksTab projectId={projectId} />
            )}
          </div>
          {dialog === "collaborators" && (
            <CollaboratorsModal
              project={project}
              userId={userId}
              onClose={() => changeDialog()}
              t={t}
              onInvite={async (username, role) => {
                const invitation = await projectsApi.invite(
                  projectId,
                  username,
                  role,
                );
                setProject(
                  (current) =>
                    current && {
                      ...current,
                      members: [
                        ...current.members.filter(
                          (member) => member.userId !== invitation.userId,
                        ),
                        invitation,
                      ],
                    },
                );
              }}
              onRemove={async (memberId) => {
                await projectsApi.removeMember(projectId, memberId);
                setProject(
                  (current) =>
                    current && {
                      ...current,
                      members: current.members.filter(
                        (member) => member.userId !== memberId,
                      ),
                    },
                );
              }}
            />
          )}
          {dialog === "edit" && (
            <EditProjectModal
              project={project}
              busy={saving}
              error={actionError}
              onSave={(request) => void update(request)}
              onClose={() => changeDialog()}
              t={t}
            />
          )}
          {(dialog === "delete" || dialog === "leave") && (
            <ProjectWorkspaceDialog
              busy={saving}
              onClose={() => changeDialog()}
              t={t}
              title={
                dialog === "delete"
                  ? t("Delete project?", "حذف المشروع؟")
                  : t("Leave project?", "مغادرة المشروع؟")
              }
            >
              <p>
                {dialog === "delete"
                  ? t(
                      "This removes the project, its tasks, and its documents for everyone.",
                      "سيُحذف المشروع ومهامه وملفاته لدى الجميع.",
                    )
                  : t(
                      "You’ll lose access to this project and its contents.",
                      "ستفقد الوصول إلى المشروع ومحتوياته.",
                    )}
              </p>
              {actionError && (
                <p className={styles.feedback} role="alert">
                  {actionError}
                </p>
              )}
              <div className={styles.dialogActions}>
                <button
                  type="button"
                  className={styles.button}
                  disabled={saving}
                  autoFocus
                  onClick={() => changeDialog()}
                >
                  {t("Cancel", "إلغاء")}
                </button>
                <button
                  type="button"
                  className={`${styles.button} ${styles.danger}`}
                  disabled={saving}
                  onClick={() => void finishRemoval(dialog)}
                >
                  {saving
                    ? t("Saving…", "جارٍ الحفظ…")
                    : dialog === "delete"
                      ? t("Delete project", "حذف المشروع")
                      : t("Leave project", "مغادرة المشروع")}
                </button>
              </div>
            </ProjectWorkspaceDialog>
          )}
        </>
      )}
    </main>
  );
}
