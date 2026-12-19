import { useEffect, useId, useRef } from "react";
import type { ReactNode } from "react";
import styles from "../pages/ProjectWorkspacePage.module.css";

export type WorkspaceText = (english: string, arabic: string) => string;

interface Props {
  title: string;
  busy: boolean;
  onClose: () => void;
  t: WorkspaceText;
  children: ReactNode;
}

export function ProjectWorkspaceDialog({
  title,
  busy,
  onClose,
  t,
  children,
}: Props) {
  const ref = useRef<HTMLDialogElement>(null);
  const titleId = useId();

  useEffect(() => {
    const dialog = ref.current;
    const opener = document.activeElement;
    if (dialog && !dialog.open) dialog.showModal();
    return () => {
      if (dialog?.open) dialog.close();
      if (opener instanceof HTMLElement && opener.isConnected) opener.focus();
    };
  }, []);

  return (
    <dialog
      ref={ref}
      className={styles.dialog}
      aria-labelledby={titleId}
      onCancel={(event) => {
        event.preventDefault();
        if (!busy) onClose();
      }}
    >
      <header className={styles.dialogHeader}>
        <h2 id={titleId}>{title}</h2>
        <button
          type="button"
          className={styles.button}
          disabled={busy}
          onClick={onClose}
          aria-label={t("Close", "إغلاق")}
        >
          ×
        </button>
      </header>
      {children}
    </dialog>
  );
}
