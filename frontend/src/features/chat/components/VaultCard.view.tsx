import { useChatT } from "../i18n/chat.strings";
import type { ChatAttachedItem } from "../types/chat.types";
import { ChatIcon } from "./ChatIcons";
import styles from "./MessageBubble.module.css";

interface VaultCardProps {
  readonly item: ChatAttachedItem;
}

export function VaultCard({ item }: VaultCardProps) {
  const { t } = useChatT();
  const isRemoved = item.state === "REMOVED";
  const typeLabel =
    item.type === "SHEET"
      ? t("sheet")
      : item.type === "LAB"
        ? t("lab")
        : t("lecture");

  const metaParts: string[] = [];
  if (item.subject) metaParts.push(item.subject);
  if (item.deadline) metaParts.push(item.deadline);
  if (item.problemCount !== undefined) {
    metaParts.push(`${item.problemCount}`);
  }

  return (
    <div
      className={`${styles.vaultCard} ${isRemoved ? styles.vaultRemoved : ""}`}
    >
      <span className={styles.vaultTile}>
        <ChatIcon name={item.type === "LECTURE" ? "book" : "sheet"} size={18} />
        <small>{typeLabel}</small>
      </span>

      <div className={styles.vaultInfo}>
        <strong className={styles.vaultTitle}>{item.title}</strong>
        <span className={styles.vaultMeta}>
          {isRemoved ? t("noLongerAvailable") : metaParts.join(" · ")}
        </span>
        {item.state === "UPDATED" ? (
          <span className={styles.vaultStateChip}>
            <span className={styles.diamond} aria-hidden="true" />
            {t("updated")}
          </span>
        ) : null}
        {isRemoved ? (
          <span className={styles.vaultStateChip}>
            <span className={styles.square} aria-hidden="true" />
            {t("removed")}
          </span>
        ) : null}
      </div>

      {!isRemoved ? (
        <button
          type="button"
          className={styles.vaultOpenBtn}
          disabled
          aria-disabled="true"
        >
          <span>{t("open")}</span>
          <ChatIcon name="fwd" size={14} className={styles.flipRtl} />
        </button>
      ) : null}
    </div>
  );
}
