import { useState } from "react";
import { useChatT } from "../i18n/chat.strings";
import { ChatConflictError } from "../services/chatApi";
import type { MuteDuration } from "../types/chat.types";
import styles from "./MuteUserModal.module.css";

export interface MuteUserModalProps {
  readonly targetUserName: string;
  readonly onMute: (duration: MuteDuration, reason?: string) => Promise<void>;
  readonly onUnmute: () => Promise<void>;
  readonly onClose: () => void;
}

const DURATIONS: ReadonlyArray<{
  value: MuteDuration;
  labelKey: "duration1h" | "duration24h" | "durationIndefinite";
}> = [
  { value: "ONE_HOUR", labelKey: "duration1h" },
  { value: "ONE_DAY", labelKey: "duration24h" },
  { value: "INDEFINITE", labelKey: "durationIndefinite" },
];

export function MuteUserModal({
  targetUserName,
  onMute,
  onUnmute,
  onClose,
}: MuteUserModalProps) {
  const { t } = useChatT();
  const [duration, setDuration] = useState<MuteDuration>("ONE_HOUR");
  const [reason, setReason] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [alreadyMuted, setAlreadyMuted] = useState(false);

  const handleSubmit = async () => {
    setSubmitting(true);
    setAlreadyMuted(false);
    try {
      await onMute(duration, reason.trim() || undefined);
      onClose();
    } catch (err: unknown) {
      if (err instanceof ChatConflictError) {
        setAlreadyMuted(true);
      }
    } finally {
      setSubmitting(false);
    }
  };

  const handleUnmute = async () => {
    setSubmitting(true);
    try {
      await onUnmute();
      onClose();
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className={styles.backdrop} role="dialog" aria-modal="true">
      <div className={styles.modal}>
        <h2 className={styles.title}>
          {t("muteUser")} · {targetUserName}
        </h2>

        <div className={styles.durations}>
          {DURATIONS.map((opt) => (
            <button
              key={opt.value}
              type="button"
              className={`${styles.durationBtn} ${
                duration === opt.value ? styles.durationActive : ""
              }`}
              aria-pressed={duration === opt.value}
              onClick={() => setDuration(opt.value)}
            >
              {t(opt.labelKey)}
            </button>
          ))}
        </div>

        <textarea
          className={styles.reasonInput}
          rows={2}
          placeholder={t("reasonOptional")}
          value={reason}
          onChange={(e) => setReason(e.target.value)}
        />

        {alreadyMuted ? (
          <div className={styles.conflictBox} role="alert">
            <span>{t("alreadyMuted")}</span>
            <button
              type="button"
              className={styles.unmuteBtn}
              disabled={submitting}
              onClick={() => void handleUnmute()}
            >
              {t("unmuteUser")}
            </button>
          </div>
        ) : null}

        <div className={styles.actions}>
          <button
            type="button"
            className={styles.cancelBtn}
            disabled={submitting}
            onClick={onClose}
          >
            {t("cancel")}
          </button>
          <button
            type="button"
            className={styles.submitBtn}
            disabled={submitting}
            onClick={() => void handleSubmit()}
          >
            {submitting ? t("muting") : t("mute")}
          </button>
        </div>
      </div>
    </div>
  );
}
