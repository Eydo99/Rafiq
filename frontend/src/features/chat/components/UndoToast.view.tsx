import { useEffect, useState } from "react";
import { useChatT } from "../i18n/chat.strings";
import styles from "./UndoToast.module.css";

const UNDO_DURATION_MS = 15_000;

export interface UndoToastProps {
  readonly messageId: string;
  readonly onUndo: () => void;
  readonly onExpire: () => void;
}

export function UndoToast({ messageId, onUndo, onExpire }: UndoToastProps) {
  const { t } = useChatT();
  const [remainingMs, setRemainingMs] = useState(UNDO_DURATION_MS);

  useEffect(() => {
    setRemainingMs(UNDO_DURATION_MS);
    const startedAt = Date.now();

    const interval = window.setInterval(() => {
      const elapsed = Date.now() - startedAt;
      const next = Math.max(0, UNDO_DURATION_MS - elapsed);
      setRemainingMs(next);
      if (next === 0) {
        window.clearInterval(interval);
        onExpire();
      }
    }, 100);

    return () => {
      window.clearInterval(interval);
    };
  }, [messageId, onExpire]);

  const percent = (remainingMs / UNDO_DURATION_MS) * 100;

  return (
    <div className={styles.toast} role="status" aria-live="polite">
      <div className={styles.row}>
        <span>{t("messageDeleted")}</span>
        <button type="button" className={styles.undoBtn} onClick={onUndo}>
          {t("undo")}
        </button>
      </div>
      <div className={styles.progressTrack} aria-hidden="true">
        <div
          className={styles.progressBar}
          style={{ width: `${percent}%` }}
        />
      </div>
    </div>
  );
}
