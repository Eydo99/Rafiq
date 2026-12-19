import { useEffect, useRef, useState } from "react";
import type { ProjectTaskStatus } from "./projectTasksApi";
import styles from "./TaskStatusDropdown.module.css";

export interface TaskStatusMeta {
  readonly value: ProjectTaskStatus;
  readonly glyph: string;
  readonly label: string;
}

export const TASK_STATUS_OPTIONS: readonly TaskStatusMeta[] = [
  { value: "TODO", glyph: "○", label: "To Do" },
  { value: "DOING", glyph: "◐", label: "Doing" },
  { value: "REVIEW", glyph: "◎", label: "Review" },
  { value: "DONE", glyph: "●", label: "Done" },
];

export interface TaskStatusDropdownProps {
  readonly value: ProjectTaskStatus;
  readonly onChange: (nextStatus: ProjectTaskStatus) => void;
  readonly disabled?: boolean;
  readonly ariaLabel?: string;
}

const STATUS_CLASS: Record<ProjectTaskStatus, string> = {
  TODO: styles.statusTODO,
  DOING: styles.statusDOING,
  REVIEW: styles.statusREVIEW,
  DONE: styles.statusDONE,
};

export function TaskStatusDropdown({
  value,
  onChange,
  disabled = false,
  ariaLabel = "Task status",
}: TaskStatusDropdownProps) {
  const [open, setOpen] = useState(false);
  const containerRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return;

    const handleMouseDown = (event: MouseEvent) => {
      if (
        containerRef.current &&
        !containerRef.current.contains(event.target as Node)
      ) {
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

  const current =
    TASK_STATUS_OPTIONS.find((opt) => opt.value === value) ??
    TASK_STATUS_OPTIONS[0];

  const handleSelect = (nextStatus: ProjectTaskStatus) => {
    setOpen(false);
    if (nextStatus !== value) {
      onChange(nextStatus);
    }
  };

  return (
    <div ref={containerRef} className={styles.wrapper}>
      <button
        type="button"
        className={`${styles.trigger} ${STATUS_CLASS[value]}`}
        aria-label={ariaLabel}
        aria-haspopup="listbox"
        aria-expanded={open}
        disabled={disabled}
        onClick={() => setOpen((prev) => !prev)}
      >
        <span className={styles.triggerLabel}>
          <span className={styles.glyph} aria-hidden="true">
            {current.glyph}
          </span>
          <span>{current.label}</span>
        </span>
        <span
          className={`${styles.chevron} ${open ? styles.chevronOpen : ""}`}
          aria-hidden="true"
        >
          <svg
            width="14"
            height="14"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            strokeWidth="2.4"
            strokeLinecap="round"
            strokeLinejoin="round"
          >
            <polyline points="6 9 12 15 18 9" />
          </svg>
        </span>
      </button>

      {open && (
        <ul className={styles.popover} role="listbox" aria-label={ariaLabel}>
          {TASK_STATUS_OPTIONS.map((option) => {
            const isSelected = option.value === value;
            return (
              <li key={option.value} role="none">
                <button
                  type="button"
                  role="option"
                  aria-selected={isSelected}
                  className={`${styles.option} ${
                    isSelected ? styles.optionSelected : ""
                  }`}
                  onClick={() => handleSelect(option.value)}
                >
                  <span className={styles.glyph} aria-hidden="true">
                    {option.glyph}
                  </span>
                  <span>{option.label}</span>
                </button>
              </li>
            );
          })}
        </ul>
      )}
    </div>
  );
}
