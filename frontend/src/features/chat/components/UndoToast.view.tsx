import { useEffect, useRef, useState } from "react";
import { useChatT } from "../i18n/chat.strings";
import styles from "./UndoToast.module.css";

export interface UndoToastProps {
  readonly id: string;
  readonly durationMs: number;
  readonly expiresAt: number;
  readonly onUndo: () => void;
  readonly onExpire: () => void;
}

export function UndoToast({
  id,
  durationMs,
  expiresAt,
  onUndo,
  onExpire,
}: UndoToastProps) {
  const { t } = useChatT();
  const onExpireRef = useRef(onExpire);
  onExpireRef.current = onExpire;

  const [progress, setProgress] = useState<number>(() => {
    if (durationMs <= 0) return 0;
    return Math.max(0, Math.min(1, (expiresAt - Date.now()) / durationMs));
  });

  // Single immutable deadline timer — never resets on re-render, room switch, or blur/focus
  useEffect(() => {
    const remaining = Math.max(0, expiresAt - Date.now());
    if (remaining === 0) {
      onExpireRef.current();
      return;
    }

    const timer = window.setTimeout(() => {
      onExpireRef.current();
    }, remaining);

    return () => {
      window.clearTimeout(timer);
    };
  }, [id, expiresAt]);

  // Smooth progress bar driven strictly from immutable expiresAt / durationMs
  useEffect(() => {
    if (durationMs <= 0) {
      setProgress(0);
      return;
    }

    let rafId = 0;
    const tick = () => {
      const next = Math.max(
        0,
        Math.min(1, (expiresAt - Date.now()) / durationMs),
      );
      setProgress(next);
      if (next > 0) {
        rafId = window.requestAnimationFrame(tick);
      }
    };

    rafId = window.requestAnimationFrame(tick);
    return () => {
      window.cancelAnimationFrame(rafId);
    };
  }, [id, expiresAt, durationMs]);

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
          style={{ width: `${progress * 100}%` }}
        />
      </div>
    </div>
  );
}
