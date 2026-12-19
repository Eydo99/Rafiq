import {
  useCallback,
  useEffect,
  useLayoutEffect,
  useRef,
  useState,
} from "react";
import { intlLocale, useChatT } from "../i18n/chat.strings";
import type { ChatRole, LocalMessage } from "../types/chat.types";
import { MessageBubble } from "./MessageBubble.view";
import styles from "./MessageList.module.css";

const GROUP_WINDOW_MS = 5 * 60 * 1000;

interface MessageListProps {
  readonly roomId: string | null;
  readonly messages: ReadonlyArray<LocalMessage>;
  readonly currentUserId: string | null;
  readonly currentUserRole?: ChatRole | "MEMBER";
  readonly isLoadingRooms?: boolean;
  readonly isLoadingInitial: boolean;
  readonly isLoadingEarlier: boolean;
  readonly hasMore: boolean;
  readonly error: string | null;
  readonly onLoadEarlier: () => void;
  readonly onRetry: (clientMessageId: string) => void;
  readonly onDeleteMessage?: (messageId: string) => void;
  readonly onMuteUser?: (userId: string, displayName: string) => void;
  readonly onUnmuteUser?: (userId: string) => void;
  readonly pinnedIds?: ReadonlySet<string>;
  readonly onTogglePin?: (messageId: string, pinned: boolean) => void;
}

function dayKey(iso: string): string {
  const d = new Date(iso);
  return `${d.getFullYear()}-${d.getMonth()}-${d.getDate()}`;
}

export function MessageList({
  roomId,
  messages,
  currentUserId,
  currentUserRole = "MEMBER",
  isLoadingRooms = false,
  isLoadingInitial,
  isLoadingEarlier,
  hasMore,
  error,
  onLoadEarlier,
  onRetry,
  onDeleteMessage,
  onMuteUser,
  onUnmuteUser,
  pinnedIds,
  onTogglePin,
}: MessageListProps) {
  const { t, locale } = useChatT();
  const listRef = useRef<HTMLDivElement>(null);
  const atBottomRef = useRef(true);
  const prevCountRef = useRef(0);
  const prevFirstIdRef = useRef<string | null>(null);
  const prevScrollHeightRef = useRef(0);
  const [newCount, setNewCount] = useState(0);

  // Reset scroll state on room switch
  useEffect(() => {
    prevCountRef.current = 0;
    prevFirstIdRef.current = null;
    atBottomRef.current = true;
    setNewCount(0);
  }, [roomId]);

  useLayoutEffect(() => {
    const el = listRef.current;
    if (!el) return;

    const firstId = messages[0]?.id ?? null;
    const prevCount = prevCountRef.current;
    const added = messages.length - prevCount;

    if (prevCount === 0 && messages.length > 0) {
      // Initial load: jump to bottom
      el.scrollTop = el.scrollHeight;
      atBottomRef.current = true;
      setNewCount(0);
    } else if (
      added > 0 &&
      firstId !== prevFirstIdRef.current &&
      prevFirstIdRef.current !== null
    ) {
      // Prepended older messages: keep scroll position stable
      const delta = el.scrollHeight - prevScrollHeightRef.current;
      el.scrollTop += delta;
    } else if (added > 0) {
      // Appended new message(s)
      const last = messages[messages.length - 1];
      const isOwn = last && currentUserId && last.senderId === currentUserId;
      if (atBottomRef.current || isOwn) {
        el.scrollTop = el.scrollHeight;
        setNewCount(0);
      } else {
        setNewCount((c) => c + added);
      }
    }

    prevCountRef.current = messages.length;
    prevFirstIdRef.current = firstId;
    prevScrollHeightRef.current = el.scrollHeight;
  }, [messages, currentUserId]);

  const handleScroll = useCallback(() => {
    const el = listRef.current;
    if (!el) return;
    const nearBottom = el.scrollHeight - el.scrollTop - el.clientHeight < 48;
    atBottomRef.current = nearBottom;
    if (nearBottom) {
      setNewCount(0);
    }
    if (el.scrollTop < 24 && hasMore && !isLoadingEarlier) {
      prevScrollHeightRef.current = el.scrollHeight;
      onLoadEarlier();
    }
  }, [hasMore, isLoadingEarlier, onLoadEarlier]);

  const jumpToBottom = useCallback(() => {
    const el = listRef.current;
    if (!el) return;
    el.scrollTop = el.scrollHeight;
    atBottomRef.current = true;
    setNewCount(0);
  }, []);

  const formatDayLabel = (iso: string): string => {
    const date = new Date(iso);
    const now = new Date();
    const yesterday = new Date(now);
    yesterday.setDate(now.getDate() - 1);

    if (dayKey(iso) === dayKey(now.toISOString())) return t("today");
    if (dayKey(iso) === dayKey(yesterday.toISOString())) return t("yesterday");
    return date.toLocaleDateString(intlLocale(locale), {
      weekday: "short",
      day: "numeric",
      month: "short",
    });
  };

  let latestOwnIndex = -1;
  if (currentUserId) {
    for (let i = messages.length - 1; i >= 0; i -= 1) {
      if (messages[i].senderId === currentUserId) {
        latestOwnIndex = i;
        break;
      }
    }
  }

  let lastDay = "";

  return (
    <div className={styles.wrapper}>
      <div
        ref={listRef}
        className={styles.list}
        onScroll={handleScroll}
        role="log"
        aria-live="polite"
      >
        {(isLoadingRooms || isLoadingInitial || !roomId) &&
        messages.length === 0 ? (
          <p className={styles.loadingRow} role="status">
            {t("loadingRoom")}
          </p>
        ) : error ? (
          <p className={styles.emptyState} role="alert">
            {t("historyError")}
          </p>
        ) : (
          <>
            {isLoadingEarlier ? (
              <p className={styles.loadingRow} role="status">
                {t("loadingEarlier")}
              </p>
            ) : !hasMore && messages.length > 0 ? (
              <p className={styles.startNotice}>{t("startOfRoom")}</p>
            ) : null}

            {!isLoadingRooms &&
            !isLoadingInitial &&
            roomId !== null &&
            messages.length === 0 ? (
              <p className={styles.emptyState}>{t("noMessagesYet")}</p>
            ) : null}

            {messages.map((msg, index) => {
              const currentDay = dayKey(msg.createdAt);
              const showDay = currentDay !== lastDay;
              lastDay = currentDay;

              const prev = index > 0 ? messages[index - 1] : null;
              const withinWindow =
                prev !== null &&
                Math.abs(
                  new Date(msg.createdAt).getTime() -
                    new Date(prev.createdAt).getTime(),
                ) <= GROUP_WINDOW_MS;

              const isGrouped =
                !showDay &&
                prev !== null &&
                prev.senderId === msg.senderId &&
                (prev.kind ?? "TEXT") === "TEXT" &&
                (msg.kind ?? "TEXT") === "TEXT" &&
                !msg.replyTo &&
                withinWindow;

              const isOwn = Boolean(
                currentUserId && msg.senderId === currentUserId,
              );

              return (
                <div key={msg.id}>
                  {showDay ? (
                    <div className={styles.daySeparator}>
                      <span>{formatDayLabel(msg.createdAt)}</span>
                    </div>
                  ) : null}
                  <MessageBubble
                    message={msg}
                    isOwn={isOwn}
                    showHeader={!isGrouped}
                    isLatestOwn={index === latestOwnIndex}
                    currentUserRole={currentUserRole}
                    onRetry={onRetry}
                    onDelete={onDeleteMessage}
                    onMuteUser={onMuteUser}
                    onUnmuteUser={onUnmuteUser}
                    isPinned={pinnedIds?.has(msg.id)}
                    onTogglePin={onTogglePin}
                  />
                </div>
              );
            })}
          </>
        )}
      </div>

      {newCount > 0 ? (
        <button type="button" className={styles.newPill} onClick={jumpToBottom}>
          <span>{t("newMessages", { n: newCount })}</span>
          <span aria-hidden="true">↓</span>
        </button>
      ) : null}
    </div>
  );
}
