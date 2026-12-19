import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { useBrowserSession } from "../../auth/useBrowserSession";
import { useProjectEventRevision } from "../hooks/useProjectEvents";
import {
  getAssignees,
  getTasks,
  updateTask,
  type ProjectAssignee,
  type ProjectTask,
  type ProjectTaskStatus,
} from "./projectTasksApi";
import { DeleteTaskModal } from "./DeleteTaskModal";
import { TaskModal } from "./TaskModal";
import { TASK_STATUS_OPTIONS, TaskStatusDropdown } from "./TaskStatusDropdown";
import styles from "./ProjectTasksTab.module.css";

export interface ProjectTasksTabProps {
  readonly projectId: string;
}

type StatusFilter = "ALL" | ProjectTaskStatus;
type MemberFilter = "ALL" | "ME" | string;

const STATUS_FILTER_CHIPS: readonly {
  readonly value: StatusFilter;
  readonly label: string;
}[] = [
  { value: "ALL", label: "All" },
  ...TASK_STATUS_OPTIONS.map((opt) => ({
    value: opt.value as StatusFilter,
    label: opt.label,
  })),
];

function formatDueChipInfo(isoDate: string): {
  label: string;
  tooltip: string;
} {
  const date = new Date(isoDate);
  if (Number.isNaN(date.getTime())) {
    return { label: "", tooltip: "" };
  }
  const datePart = new Intl.DateTimeFormat("en-US", {
    month: "short",
    day: "numeric",
  }).format(date);
  const isEndOfDay = date.getHours() === 23 && date.getMinutes() === 59;
  if (isEndOfDay) {
    return {
      label: datePart,
      tooltip: new Intl.DateTimeFormat("en-US", {
        month: "short",
        day: "numeric",
        year: "numeric",
      }).format(date),
    };
  }
  const timePart = new Intl.DateTimeFormat("en-US", {
    hour: "numeric",
    minute: "2-digit",
  }).format(date);
  return {
    label: `${datePart} · ${timePart}`,
    tooltip: new Intl.DateTimeFormat("en-US", {
      month: "short",
      day: "numeric",
      year: "numeric",
      hour: "numeric",
      minute: "2-digit",
    }).format(date),
  };
}

function isTaskOverdue(task: ProjectTask): boolean {
  if (!task.dueDate || task.status === "DONE") {
    return false;
  }
  const due = new Date(task.dueDate);
  if (Number.isNaN(due.getTime())) {
    return false;
  }
  return due.getTime() < Date.now();
}

interface TaskRowActionMenuProps {
  readonly taskTitle: string;
  readonly onEdit: () => void;
  readonly onDelete: () => void;
}

function TaskRowActionMenu({
  taskTitle,
  onEdit,
  onDelete,
}: TaskRowActionMenuProps) {
  const [open, setOpen] = useState(false);
  const menuRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return;

    const handleMouseDown = (event: MouseEvent) => {
      if (menuRef.current && !menuRef.current.contains(event.target as Node)) {
        setOpen(false);
      }
    };

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === "Escape") {
        setOpen(false);
      }
    };

    document.addEventListener("mousedown", handleMouseDown);
    document.addEventListener("keydown", handleKeyDown);
    return () => {
      document.removeEventListener("mousedown", handleMouseDown);
      document.removeEventListener("keydown", handleKeyDown);
    };
  }, [open]);

  return (
    <div ref={menuRef} className={styles.menuWrap}>
      <button
        type="button"
        className={styles.menuTrigger}
        aria-label={`Task actions for ${taskTitle}`}
        aria-haspopup="menu"
        aria-expanded={open}
        onClick={() => setOpen((prev) => !prev)}
      >
        <svg
          width="16"
          height="16"
          viewBox="0 0 24 24"
          fill="currentColor"
          aria-hidden="true"
        >
          <circle cx="5" cy="12" r="2" />
          <circle cx="12" cy="12" r="2" />
          <circle cx="19" cy="12" r="2" />
        </svg>
      </button>

      {open && (
        <div className={styles.menuPopover} role="menu">
          <button
            type="button"
            role="menuitem"
            className={styles.menuItem}
            onClick={() => {
              setOpen(false);
              onEdit();
            }}
          >
            Edit
          </button>
          <button
            type="button"
            role="menuitem"
            className={`${styles.menuItem} ${styles.menuItemDanger}`}
            onClick={() => {
              setOpen(false);
              onDelete();
            }}
          >
            Delete
          </button>
        </div>
      )}
    </div>
  );
}

export function ProjectTasksTab({ projectId }: ProjectTasksTabProps) {
  const { account } = useBrowserSession();
  const currentUserId = account?.userId ?? null;

  const [tasks, setTasks] = useState<ProjectTask[]>([]);
  const [assignees, setAssignees] = useState<ProjectAssignee[]>([]);
  const [loading, setLoading] = useState(true);
  const [loadError, setLoadError] = useState<string | null>(null);
  const [statusError, setStatusError] = useState<string | null>(null);

  const [statusFilter, setStatusFilter] = useState<StatusFilter>("ALL");
  const [memberFilter, setMemberFilter] = useState<MemberFilter>("ALL");
  const [taskModalState, setTaskModalState] = useState<
    | { readonly open: false }
    | { readonly open: true; readonly task: ProjectTask | null }
  >({ open: false });
  const [deletingTask, setDeletingTask] = useState<ProjectTask | null>(null);

  const tasksEventRevision = useProjectEventRevision(
    "TASKS_CHANGED",
    projectId,
  );
  const projectEventRevision = useProjectEventRevision(
    "PROJECT_CHANGED",
    projectId,
  );

  const syncTasksInBackground = useCallback(async () => {
    if (!projectId) return;
    try {
      const freshTasks = await getTasks(projectId);
      setTasks(freshTasks);
    } catch {
      // Keep current optimistic/reconciled local state on background refresh failure
    }
  }, [projectId]);

  const syncAssigneesInBackground = useCallback(async () => {
    if (!projectId) return;
    try {
      const freshAssignees = await getAssignees(projectId);
      setAssignees(freshAssignees);
    } catch {
      // Keep current assignees state on background refresh failure
    }
  }, [projectId]);

  useEffect(() => {
    if (tasksEventRevision === 0) return;
    void syncTasksInBackground();
  }, [tasksEventRevision, syncTasksInBackground]);

  useEffect(() => {
    if (projectEventRevision === 0) return;
    void syncAssigneesInBackground();
  }, [projectEventRevision, syncAssigneesInBackground]);

  const loadData = useCallback(async () => {
    if (!projectId) {
      setTasks([]);
      setAssignees([]);
      setLoading(false);
      return;
    }

    setLoading(true);
    setLoadError(null);
    try {
      const [fetchedTasks, fetchedAssignees] = await Promise.all([
        getTasks(projectId),
        getAssignees(projectId),
      ]);
      setTasks(fetchedTasks);
      setAssignees(fetchedAssignees);
    } catch {
      setLoadError("Could not load project tasks. Please try again.");
    } finally {
      setLoading(false);
    }
  }, [projectId]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const filteredTasks = useMemo(() => {
    return tasks.filter((task) => {
      const matchesStatus =
        statusFilter === "ALL" || task.status === statusFilter;
      const matchesMember =
        memberFilter === "ALL"
          ? true
          : memberFilter === "ME"
            ? currentUserId !== null && task.assigneeId === currentUserId
            : task.assigneeId === memberFilter;
      return matchesStatus && matchesMember;
    });
  }, [tasks, statusFilter, memberFilter, currentUserId]);

  const handleStatusChange = async (
    task: ProjectTask,
    nextStatus: ProjectTaskStatus,
  ) => {
    const previousStatus = task.status;
    setStatusError(null);

    setTasks((prev) =>
      prev.map((item) =>
        item.id === task.id ? { ...item, status: nextStatus } : item,
      ),
    );

    try {
      const updated = await updateTask(projectId, task.id, {
        status: nextStatus,
      });
      setTasks((prev) =>
        prev.map((item) => (item.id === task.id ? updated : item)),
      );
    } catch {
      setTasks((prev) =>
        prev.map((item) =>
          item.id === task.id ? { ...item, status: previousStatus } : item,
        ),
      );
      setStatusError(`Failed to update status for "${task.title}".`);
    }
  };

  const handleNewTaskClick = () => {
    setTaskModalState({ open: true, task: null });
  };

  const handleEditTaskClick = (task: ProjectTask) => {
    setTaskModalState({ open: true, task });
  };

  const handleDeleteTaskClick = (task: ProjectTask) => {
    setDeletingTask(task);
  };

  const handleTaskSaved = (savedTask: ProjectTask, mode: "create" | "edit") => {
    setTasks((prev) =>
      mode === "create"
        ? [savedTask, ...prev]
        : prev.map((item) => (item.id === savedTask.id ? savedTask : item)),
    );
    setTaskModalState({ open: false });
  };

  const handleTaskDeleted = (taskId: string) => {
    setTasks((prev) => prev.filter((item) => item.id !== taskId));
    setDeletingTask(null);
  };

  const handleClearFilters = () => {
    setStatusFilter("ALL");
    setMemberFilter("ALL");
  };

  if (loading) {
    return (
      <section aria-label="Project tasks" className={styles.container}>
        <div className={styles.stateCard} role="status" aria-live="polite">
          <h2 className={styles.stateTitle}>Loading tasks…</h2>
          <p className={styles.stateSubtitle}>
            Fetching tasks and collaborators for this project.
          </p>
        </div>
      </section>
    );
  }

  if (loadError) {
    return (
      <section aria-label="Project tasks" className={styles.container}>
        <div className={styles.stateCard} role="alert">
          <h2 className={styles.stateTitle}>Unable to load tasks</h2>
          <p className={styles.stateSubtitle}>{loadError}</p>
          <button
            type="button"
            className={styles.outlineBtn}
            onClick={() => void loadData()}
          >
            Retry
          </button>
        </div>
      </section>
    );
  }

  return (
    <section aria-label="Project tasks" className={styles.container}>
      <div className={styles.toolbar}>
        <div
          className={styles.chips}
          role="group"
          aria-label="Filter by status"
        >
          {STATUS_FILTER_CHIPS.map((chip) => {
            const active = statusFilter === chip.value;
            return (
              <button
                key={chip.value}
                type="button"
                aria-pressed={active}
                className={`${styles.chipBtn} ${
                  active ? styles.chipBtnActive : ""
                }`}
                onClick={() => setStatusFilter(chip.value)}
              >
                {chip.label}
              </button>
            );
          })}
        </div>

        <select
          className={styles.memberSelect}
          aria-label="Filter by member"
          value={memberFilter}
          onChange={(e) => setMemberFilter(e.target.value)}
        >
          <option value="ALL">All members</option>
          <option value="ME">Assigned to me</option>
          {assignees.map((member) => (
            <option key={member.userId} value={member.userId}>
              @{member.username}
            </option>
          ))}
        </select>

        <button
          type="button"
          className={styles.primaryBtn}
          onClick={handleNewTaskClick}
        >
          + New task
        </button>
      </div>

      {statusError && (
        <div className={styles.errorBanner} role="alert">
          <span>{statusError}</span>
          <button
            type="button"
            className={styles.dismissBtn}
            aria-label="Dismiss error"
            onClick={() => setStatusError(null)}
          >
            ×
          </button>
        </div>
      )}

      {tasks.length === 0 ? (
        <div className={styles.stateCard}>
          <h2 className={styles.stateTitle}>No tasks yet</h2>
          <p className={styles.stateSubtitle}>
            Break the project into tasks and assign them to collaborators.
          </p>
        </div>
      ) : filteredTasks.length === 0 ? (
        <div className={styles.stateCard}>
          <h2 className={styles.stateTitle}>No tasks match your filters</h2>
          <p className={styles.stateSubtitle}>
            Try switching the status chip or member filter.
          </p>
          <button
            type="button"
            className={styles.outlineBtn}
            onClick={handleClearFilters}
          >
            Clear filters
          </button>
        </div>
      ) : (
        <ul className={styles.taskList}>
          {filteredTasks.map((task) => {
            const overdue = isTaskOverdue(task);
            const dueInfo = task.dueDate
              ? formatDueChipInfo(task.dueDate)
              : { label: "", tooltip: "" };
            const initial = task.assigneeUsername
              ? task.assigneeUsername.charAt(0).toUpperCase()
              : "";

            return (
              <li key={task.id} className={styles.taskRow}>
                <TaskStatusDropdown
                  value={task.status}
                  ariaLabel={`Status for ${task.title}`}
                  onChange={(nextStatus) =>
                    void handleStatusChange(task, nextStatus)
                  }
                />

                <div className={styles.taskMain}>
                  <span
                    className={`${styles.taskTitle} ${
                      task.status === "DONE" ? styles.taskTitleDone : ""
                    }`}
                  >
                    {task.title}
                  </span>
                  {task.description && (
                    <span className={styles.taskDescription}>
                      {task.description}
                    </span>
                  )}
                </div>

                <div className={styles.taskMeta}>
                  {task.assigneeId && task.assigneeUsername ? (
                    <span className={styles.assignee}>
                      <span className={styles.avatar} aria-hidden="true">
                        {initial}
                      </span>
                      <span>@{task.assigneeUsername}</span>
                    </span>
                  ) : (
                    <span className={styles.unassigned}>Unassigned</span>
                  )}

                  {dueInfo.label && (
                    <span
                      title={dueInfo.tooltip}
                      className={`${styles.dueChip} ${
                        overdue ? styles.dueChipOverdue : ""
                      }`}
                    >
                      {overdue && (
                        <svg
                          width="13"
                          height="13"
                          viewBox="0 0 24 24"
                          fill="none"
                          stroke="currentColor"
                          strokeWidth="2.2"
                          strokeLinecap="round"
                          strokeLinejoin="round"
                          aria-hidden="true"
                        >
                          <path d="M10.29 3.86L1.82 18a2 2 0 0 0 1.71 3h16.94a2 2 0 0 0 1.71-3L13.71 3.86a2 2 0 0 0-3.42 0z" />
                          <line x1="12" y1="9" x2="12" y2="13" />
                          <line x1="12" y1="17" x2="12.01" y2="17" />
                        </svg>
                      )}
                      <span>
                        {overdue ? "Overdue" : "Due"} {dueInfo.label}
                      </span>
                    </span>
                  )}

                  <TaskRowActionMenu
                    taskTitle={task.title}
                    onEdit={() => handleEditTaskClick(task)}
                    onDelete={() => handleDeleteTaskClick(task)}
                  />
                </div>
              </li>
            );
          })}
        </ul>
      )}

      {taskModalState.open && (
        <TaskModal
          projectId={projectId}
          assignees={assignees}
          initialTask={taskModalState.task}
          onClose={() => setTaskModalState({ open: false })}
          onSaved={handleTaskSaved}
        />
      )}

      {deletingTask && (
        <DeleteTaskModal
          projectId={projectId}
          task={deletingTask}
          onClose={() => setDeletingTask(null)}
          onDeleted={handleTaskDeleted}
        />
      )}
    </section>
  );
}
