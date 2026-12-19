import { useEffect, useRef, type Ref } from "react";
import { intlLocale, useChatT } from "../i18n/chat.strings";
import type { ChatMessage } from "../types/chat.types";
import { ChatIcon } from "./ChatIcons";
import styles from "./PinnedAnnouncements.module.css";

interface PinnedAnnouncementBarProps {
  readonly latest: ChatMessage;
  readonly panelId: string;
  readonly expanded: boolean;
  readonly onOpen: () => void;
  readonly openButtonRef: Ref<HTMLButtonElement>;
}

export function PinnedAnnouncementBar({
  latest,
  panelId,
  expanded,
  onOpen,
  openButtonRef,
}: PinnedAnnouncementBarProps) {
  const { t } = useChatT();
  return (
    <div className={styles.bar}>
      <ChatIcon name="pin" />
      <div className={styles.preview}>
        <strong>{t("pinned")}</strong>
        <p dir="auto">{latest.body}</p>
      </div>
      <button
        ref={openButtonRef}
        type="button"
        className={styles.button}
        aria-expanded={expanded}
        aria-controls={expanded ? panelId : undefined}
        onClick={onOpen}
      >
        {t("seeAllPinned")}
      </button>
    </div>
  );
}

interface PinnedAnnouncementsPanelProps {
  readonly id: string;
  readonly messages: readonly ChatMessage[];
  readonly loading: boolean;
  readonly error: boolean;
  readonly onClose: () => void;
  readonly onRetry: () => void;
  readonly onUnpin?: (messageId: string) => void;
}

export function PinnedAnnouncementsPanel({
  id,
  messages,
  loading,
  error,
  onClose,
  onRetry,
  onUnpin,
}: PinnedAnnouncementsPanelProps) {
  const { t, locale } = useChatT();
  const closeRef = useRef<HTMLButtonElement>(null);
  useEffect(() => {
    closeRef.current?.focus();
  }, []);
  const tabId = `${id}-tab`;
  return (
    <aside
      className={styles.panel}
      aria-label={t("pinned")}
      onKeyDown={(event) => {
        if (event.key === "Escape") onClose();
      }}
    >
      <div className={styles.panelHeader}>
        <div role="tablist" aria-label={t("pinned")}>
          <button
            type="button"
            id={tabId}
            role="tab"
            aria-selected="true"
            aria-controls={id}
            className={styles.tab}
          >
            <ChatIcon name="pin" size={16} />
            {t("pinned")}
          </button>
        </div>
        <button
          ref={closeRef}
          type="button"
          className={styles.button}
          onClick={onClose}
        >
          {t("close")}
        </button>
      </div>
      <div
        id={id}
        role="tabpanel"
        aria-labelledby={tabId}
        className={styles.panelContent}
      >
        {loading ? <p role="status">{t("loadingPinned")}</p> : null}
        {error ? (
          <div role="alert" className={styles.notice}>
            <p>{t("pinnedError")}</p>
            <button type="button" className={styles.button} onClick={onRetry}>
              {t("retry")}
            </button>
          </div>
        ) : null}
        {!loading && !error && messages.length === 0 ? (
          <p>{t("noPinnedAnnouncements")}</p>
        ) : null}
        <ul className={styles.list}>
          {messages.map((message) => (
            <li key={message.id} className={styles.item}>
              <p dir="auto">{message.body}</p>
              <div className={styles.itemDetails}>
                <time dateTime={message.createdAt}>
                  {new Date(message.createdAt).toLocaleString(
                    intlLocale(locale),
                    {
                      dateStyle: "medium",
                      timeStyle: "short",
                    },
                  )}
                </time>
                {onUnpin ? (
                  <button
                    type="button"
                    className={styles.button}
                    onClick={() => onUnpin(message.id)}
                  >
                    {t("unpinAnnouncement")}
                  </button>
                ) : null}
              </div>
            </li>
          ))}
        </ul>
      </div>
    </aside>
  );
}
